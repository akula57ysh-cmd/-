package com.example.railbow;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class RailbowMod implements ModInitializer {

    private static class Task {
        int t;
        final Runnable r;
        Task(int t, Runnable r) { this.t = t; this.r = r; }
    }

    private static List<Task> tasks = new ArrayList<>();
    public static final Set<UUID> BUSY = new HashSet<>();

    public static void later(int ticks, Runnable r) {
        tasks.add(new Task(ticks, r));
    }

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(InvPayload.ID, InvPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            List<Task> current = tasks;
            tasks = new ArrayList<>();
            for (Task k : current) {
                if (--k.t <= 0) {
                    try { k.r.run(); } catch (Exception e) { e.printStackTrace(); }
                } else {
                    tasks.add(k);
                }
            }
        });
    }

    public static void start(ServerPlayerEntity sp, World world, BlockPos pos, int railSlot, int cartSlot) {
        PlayerInventory inv = sp.getInventory();
        boolean creative = sp.isCreative();
        int bowSlot = inv.selectedSlot;
        BUSY.add(sp.getUuid());

        // 1. выделение на рельсы
        select(sp, railSlot);

        // 2. ставим рельс, защитный блок, выделение на вагонетку
        later(2, () -> {
            world.setBlockState(pos, Blocks.RAIL.getDefaultState());
            if (!creative) take(sp, railSlot);
            shield(sp, world, pos);
            select(sp, cartSlot);
        });

        // 3. появляется вагонетка, открывается инвентарь
        TntMinecartEntity[] holder = new TntMinecartEntity[1];
        later(4, () -> {
            TntMinecartEntity cart = EntityType.TNT_MINECART.create(world, SpawnReason.TRIGGERED);
            if (cart != null) {
                cart.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY() + 0.0625, pos.getZ() + 0.5, 0f, 0f);
                world.spawnEntity(cart);
                holder[0] = cart;
            }
            if (!creative) take(sp, cartSlot);
            ServerPlayNetworking.send(sp, new InvPayload(1));
        });

        // 4. взрыв
        later(6, () -> {
            if (holder[0] != null) holder[0].discard();
            world.createExplosion(null,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    4.0f, World.ExplosionSourceType.TNT);
        });

        // 5. подкладываем из инвентаря в хотбар
        later(7, () -> {
            if (!creative) {
                refill(sp, railSlot, Items.RAIL);
                refill(sp, cartSlot, Items.TNT_MINECART);
            }
        });

        // 6. закрываем инвентарь, возвращаем лук
        later(10, () -> {
            ServerPlayNetworking.send(sp, new InvPayload(0));
            select(sp, bowSlot);
            BUSY.remove(sp.getUuid());
        });
    }

    // защитная стенка между игроком и взрывом
    private static void shield(ServerPlayerEntity sp, World world, BlockPos pos) {
        Vec3d to = Vec3d.ofCenter(pos).subtract(sp.getPos());
        if (to.length() < 2.0) return;
        double hl = Math.sqrt(to.x * to.x + to.z * to.z);
        if (hl < 0.5) return;

        int dx = (int) Math.round(to.x / hl);
        int dz = (int) Math.round(to.z / hl);
        BlockPos base = sp.getBlockPos().add(dx, 0, dz);
        BlockPos[] spots = { base, base.up() };
        boolean creative = sp.isCreative();
        PlayerInventory inv = sp.getInventory();

        for (BlockPos p : spots) {
            if (p.equals(pos) || !world.getBlockState(p).isAir()) continue;
            int slot = findBlockSlot(inv);
            if (slot < 0) return;
            ItemStack stack = inv.getStack(slot);
            Item item = stack.getItem();
            Block block = ((BlockItem) item).getBlock();
            world.setBlockState(p, block.getDefaultState());
            if (!creative) {
                stack.decrement(1);
                refill(sp, slot, item);
                sync(sp);
            }
        }
    }

    // любой блок из хотбара (кроме рельс и динамита)
    private static int findBlockSlot(PlayerInventory inv) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getStack(i);
            if (s.isEmpty()) continue;
            Item it = s.getItem();
            if (!(it instanceof BlockItem)) continue;
            if (it == Items.RAIL || it == Items.TNT) continue;
            return i;
        }
        return -1;
    }

    private static void select(ServerPlayerEntity sp, int slot) {
        if (slot < 0) return;
        sp.getInventory().selectedSlot = slot;
        sp.networkHandler.sendPacket(new UpdateSelectedSlotS2CPacket(slot));
    }

    private static void take(ServerPlayerEntity sp, int slot) {
        if (slot < 0) return;
        sp.getInventory().getStack(slot).decrement(1);
        sync(sp);
    }

    private static void refill(ServerPlayerEntity sp, int slot, Item item) {
        if (slot < 0) return;
        PlayerInventory inv = sp.getInventory();
        if (!inv.getStack(slot).isEmpty()) return;
        for (int j = 9; j < 36; j++) {
                        ItemStack s = inv.getStack(j);
            if (s.isOf(item)) {
                inv.setStack(slot, s.copy());
                inv.setStack(j, ItemStack.EMPTY);
                break;
            }
        }
        sync(sp);
    }

    private static void sync(ServerPlayerEntity sp) {
        sp.getInventory().markDirty();
        sp.playerScreenHandler.sendContentUpdates();
    }
}
