package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.menu.MachineMenu;
import com.koudesuk.photonfluxion.menu.PhotonActivatorMenu;
import com.koudesuk.photonfluxion.menu.PhotonAnalyzerMenu;
import com.koudesuk.photonfluxion.menu.RiderControllerMenu;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Photonfluxion.MODID);

    /** One menu type for every machine; the machine kind travels in the open-menu payload. */
    public static final DeferredHolder<MenuType<?>, MenuType<MachineMenu>> MACHINE =
            MENUS.register("machine", () -> IMenuTypeExtension.create(MachineMenu::fromNetwork));
    /** The Photon Activator has slots, so it gets its own menu; same open-menu payload as {@link #MACHINE}. */
    public static final DeferredHolder<MenuType<?>, MenuType<PhotonActivatorMenu>> PHOTON_ACTIVATOR =
            MENUS.register("photon_activator", () -> IMenuTypeExtension.create(PhotonActivatorMenu::fromNetwork));
    /** The Photon Analyzer's full-screen view; its contents arrive as snapshots, not data slots. */
    public static final DeferredHolder<MenuType<?>, MenuType<PhotonAnalyzerMenu>> PHOTON_ANALYZER =
            MENUS.register("photon_analyzer", () -> IMenuTypeExtension.create(PhotonAnalyzerMenu::fromNetwork));

    /** The Photon Rider Controller's list of stations also comes by itself, not in data slots. */
    public static final DeferredHolder<MenuType<?>, MenuType<RiderControllerMenu>> RIDER_CONTROLLER =
            MENUS.register("photon_rider_controller", () -> IMenuTypeExtension.create(RiderControllerMenu::fromNetwork));

    private ModMenus() {}
}
