package com.koudesuk.photonfluxion.compat.jade;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.blockentity.MachineBlockEntity;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;

/**
 * Server side: the machine's {@code diagnostics()} lines (chamber parts resolve to the controller).
 * {@link Client} shows them, one tooltip line each, only while Jade's Show Details key (Left Shift by default) is
 * held: a machine has too many lines to show them all the time. Since MC 1.21.6 Jade requires the two halves to be
 * separate objects (same pattern as Jade's own BrewingStandProvider); they share one uid.
 */
enum MachineInfoProvider implements StreamServerDataProvider<BlockAccessor, List<Component>> {
    INSTANCE;

    static final Identifier UID = Photonfluxion.id("machine");
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> CODEC =
            ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list());

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public @Nullable List<Component> streamData(BlockAccessor accessor) {
        MachineBlockEntity machine = MachineBlockEntity.at(accessor.getLevel(), accessor.getPosition());
        return machine == null ? null : machine.diagnostics();
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, List<Component>> streamCodec() {
        return CODEC;
    }

    enum Client implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public Identifier getUid() {
            return UID;
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!accessor.showDetails()) {
                return;
            }
            MachineInfoProvider.INSTANCE.decodeFromData(accessor).ifPresent(lines -> lines.forEach(tooltip::add));
        }
    }
}
