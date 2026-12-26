package com.koudesuk.photonfluxion.compat.computercraft;

import com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;

/**
 * Photon Liquefier:
 * <pre>
 * getMode()     -> "liquefy" | "restore"
 * setMode(mode) -> switches to that mode
 * </pre>
 */
public final class LiquefierPeripheral extends MachinePeripheral {
    private static final String LIQUEFY = "liquefy";
    private static final String RESTORE = "restore";

    private final PhotonLiquefierBlockEntity liquefier;

    LiquefierPeripheral(PhotonLiquefierBlockEntity liquefier) {
        super(liquefier);
        this.liquefier = liquefier;
    }

    @LuaFunction(mainThread = true)
    public final String getMode() {
        return liquefier.menuValue(PhotonLiquefierBlockEntity.RESTORING) == 1 ? RESTORE : LIQUEFY;
    }

    @LuaFunction(mainThread = true)
    public final void setMode(String mode) throws LuaException {
        liquefier.handleMenuButton(switch (mode) {
            case LIQUEFY -> PhotonLiquefierBlockEntity.BUTTON_LIQUEFY;
            case RESTORE -> PhotonLiquefierBlockEntity.BUTTON_RESTORE;
            default -> throw new LuaException("Expected \"" + LIQUEFY + "\" or \"" + RESTORE + "\"");
        });
    }
}
