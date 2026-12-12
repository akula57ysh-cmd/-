package com.example.railbow.mixin;

import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PersistentProjectileEntity.class)
public abstract class ArrowMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void railbow$tick(CallbackInfo ci) {
        PersistentProjectileEntity self = (PersistentProjectileEntity) (Object) this;
        World world = self.getWorld();
        if (world.isClient || !(self instanceof ArrowEntity)) return;
        if (!(self.getOwner() instanceof PlayerEntity player)) return;

        Vec3d vel = self.getVelocity();
        if (vel.length() < 0.3) return;

        Vec3d start = self.getPos();
        Vec3d end = start.add(vel.multiply(2.0));
        BlockHitResult hit = world.raycast(new RaycastContext(
                start, end,
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                self));
        if (hit.getType() != HitResult.Type.BLOCK) return;

        BlockPos pos = hit.getBlockPos().offset(hit.getSide());
        if (!world.getBlockState(pos).isAir()) return;
        if (!Blocks.RAIL.getDefaultState().canPlaceAt(world, pos)) return;
        double reach = player.isCreative() ? 4.5 : 4.5;
        if (player.getEyePos().distanceTo(Vec3d.ofCenter(pos)) > reach) return;
        PlayerInventory inv = player.getInventory();
        boolean creative = player.isCreative();
        int railSlot = findInHotbar(inv, Items.RAIL);
        int cartSlot = findInHotbar(inv, Items.TNT_MINECART);
        if (!creative && (railSlot < 0 || cartSlot < 0)) return;

        if (!creative) {
            use(inv, railSlot, Items.RAIL);
            use(inv, cartSlot, Items.TNT_MINECART);
            inv.markDirty();
            if (player instanceof ServerPlayerEntity sp) {
                sp.playerScreenHandler.sendContentUpdates();
                sp.currentScreenHandler.sendContentUpdates();
            }
        }

        world.setBlockState(pos, Blocks.RAIL.getDefaultState());
        // мгновенный взрыв как у вагонетки с TNT
        world.createExplosion(null,
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                4.0f, World.ExplosionSourceType.TNT);
        self.discard();
    }

    // только хотбар (слоты 0-8)
    private static int findInHotbar(PlayerInventory inv, Item item) {
        for (int i = 0; i < 9; i++) {
            if (inv.getStack(i).isOf(item)) return i;
        }
        return -1;
    }

    // тратим 1 из хотбара; если слот опустел, берём такой же из основного инвентаря (9-35)
    private static void use(PlayerInventory inv, int slot, Item item) {
        inv.getStack(slot).decrement(1);
        if (inv.getStack(slot).isEmpty()) {
            for (int j = 9; j < 36; j++) {
                ItemStack s = inv.getStack(j);
                if (s.isOf(item)) {
                    inv.setStack(slot, s.copy());
                    inv.setStack(j, ItemStack.EMPTY);
                    break;
                }
            }
        }
    }
    }
