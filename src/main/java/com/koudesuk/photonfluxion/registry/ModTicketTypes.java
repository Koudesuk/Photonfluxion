package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.TicketType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Reasons to have a chunk loaded for a moment. */
public final class ModTicketTypes {
    public static final DeferredRegister<TicketType> TICKET_TYPES = DeferredRegister.create(Registries.TICKET_TYPE, Photonfluxion.MODID);

    /**
     * Somebody is about to come by on a beam ({@code rider.PhotonRideEntity}). Only reads the chunk, nothing in it runs, and
     * lets go of it by itself after five seconds.
     */
    public static final DeferredHolder<TicketType, TicketType> PHOTON_RIDE = TICKET_TYPES.register("photon_ride",
            () -> new TicketType(100L, TicketType.FLAG_LOADING));

    private ModTicketTypes() {}
}
