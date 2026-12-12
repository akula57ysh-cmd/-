package com.example.railbow;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record InvPayload(int action) implements CustomPayload {
    public static final CustomPayload.Id<InvPayload> ID =
            new CustomPayload.Id<>(Identifier.of("railbow", "inv"));
    public static final PacketCodec<RegistryByteBuf, InvPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_INT, InvPayload::action, InvPayload::new);

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
