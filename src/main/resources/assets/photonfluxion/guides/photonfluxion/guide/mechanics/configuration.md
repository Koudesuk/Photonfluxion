---
navigation:
  title: Configuration and Compatibility
  icon: photonfluxion:wrench
  parent: mechanics.md
  position: 30
---

# Configuration and Compatibility

## Configuration

All balance values are **server** settings stored per world (`serverconfig/photonfluxion-server.toml`): collector
radius and coefficients, condenser efficiency, FE use and ranges, mirror loss, chamber FE per photon and limits, the
activator's minimum beam, photons and ingots per operation, shortest operation, photon buffer and FE, beam damage and
crossing beams (spark radius and interval), the detector range, the wrench light source view range and the Photonium
Block light budget and redstone pulse.

Edit them from *Mods → Photonfluxion → Config* while in a singleplayer world. With **Cloth Config** installed, the
screen lists every option with its description and allowed range; otherwise the NeoForge config screen is used.

## Other mods

| Mod | What it adds |
| --- | --- |
| JEI | An information page for every item; a **Photon Activator** page with its recipes; the activator is also listed on the Light Activation page |
| Jade | Machine diagnostics while you look at a machine and hold Shift (Jade's *Show Details* key) |
| Cloth Config | The config screen |
| FTB Chunks, Open Parties and Claims | Beams respect claims |
| CC: Tweaked | Machines are peripherals: `getStatus`, `getEnergy`, `getAngles`, `setAngles`, `getDiagnostics`; mirrors also `getRedstoneSteps`, `setRedstoneSteps` |
| Any FE mod | Condensers and activators accept, chambers provide standard NeoForge energy |
| Any pipe or hopper | The Photon Activator takes ingredients and gives results through standard NeoForge item access, on the faces you choose |

None of these are required. This guide itself runs on GuideME.
