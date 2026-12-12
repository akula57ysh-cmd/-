package com.example.railbow.mixin;

import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PersistentProjectileEntity.class)
public abstract class ArrowMixin {

    // true = вагонетка с TNT сразу в инвентарь
    // false = рельс + вагонетка на месте попадания
    private static final boolean GIVE_TO_PLAYER = false;

    @Inject(method = "onBlockHit", at = @At("TAIL"))
    private void railbow$onHit(BlockHitResult hit, CallbackInfo ci) {
        PersistentProjectileEntity self = (PersistentProjectileEntity) (Object) this;
        World world = self.getWorld();
        if (world.isClient || !(self instanceof ArrowEntity)) return;
        if (!(self.getOwner() instanceof PlayerEntity player)) return;

        if (GIVE_TO_PLAYER) {
            player.getInventory().offerOrDrop(new ItemStack(Items.TNT_MINECART));
            self.discard();
            return;
        }

        BlockPos pos = hit.getBlockPos().offset(hit.getSide());
        if (!world.getBlockState(pos).isAir()) return;
        if (!Blocks.RAIL.getDefaultState().canPlaceAt(world, pos)) return;

        world.setBlockState(pos, Blocks.RAIL.getDefaultState());
        TntMinecartEntity cart = EntityType.TNT_MINECART.create(world, SpawnReason.TRIGGERED);
        if (cart == null) return;
        cart.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY() + 0.0625, pos.getZ() + 0.5, 0f, 0f);
        world.spawnEntity(cart);
        self.discard();
    }
}
