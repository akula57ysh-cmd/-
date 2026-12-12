package com.example.railbow;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;

public class RailbowClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(InvPayload.ID, (payload, context) -> {
            MinecraftClient mc = context.client();
            if (mc.player == null) return;
            if (payload.action() == 1) {
                mc.setScreen(new InventoryScreen(mc.player));
            } else if (mc.currentScreen instanceof InventoryScreen) {
                mc.player.closeHandledScreen();
            }
        });
    }
}
