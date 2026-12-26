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
Block light budget and redstone pulse. Also: photons per mB of Liquid Photon, how fast it fades and how long its effects
last; rates, tanks, buffers and FE of the Photon Liquefier, the Photon Releaser and the Hard Light Projector, with the
range, width and laying time of its road; speed, acceleration and transformation of the Photon Rider; and the loss of
Entangled Mirrors.

Edit them from *Mods → Photonfluxion → Config* while in a singleplayer world. With **Cloth Config** installed, the
screen lists every option with its description and allowed range; otherwise the NeoForge config screen is used.

## Other mods

| Mod | What it adds |
| --- | --- |
| JEI | An information page for every item and for Liquid Photon; a **Photon Activator** page with its recipes; the activator is also listed on the Light Activation page; a **Photon Entanglement** page for Entangled Photon Crystals |
| Jade | Machine diagnostics while you look at a machine and hold Shift (Jade's *Show Details* key) |
| Cloth Config | The config screen |
| FTB Chunks, Open Parties and Claims | Beams respect claims |
| CC: Tweaked | Machines are peripherals: `getStatus`, `getEnergy`, `getAngles`, `setAngles`, `getDiagnostics`; mirrors also `getRedstoneSteps`, `setRedstoneSteps`; see below for more |
| Any FE mod | Condensers, activators, liquefiers and projectors accept, chambers provide standard NeoForge energy |
| Any fluid pipe or tank | Liquid Photon is a standard NeoForge fluid: pipes fill and empty the Photon Liquefier, and fill the Photon Releaser (at its back) and the Hard Light Projector |
| Any pipe or hopper | The Photon Activator takes ingredients and gives results through standard NeoForge item access, on the faces you choose |

None of these are required. This guide itself runs on GuideME.

## Computers

With CC: Tweaked every machine but the Photon Analyzer is a peripheral named `photonfluxion_` and its kind. These have
functions of their own:

| Machine | Functions |
| --- | --- |
| Photon Liquefier, Hard Light Projector | `getLiquid` |
| Photon Liquefier | `getMode`, `setMode` with `"liquefy"` or `"restore"` |
| Photon Releaser | `getPhotons`, `getOutputLimit`, `setOutputLimit` |
| Optical Shutter | `align` |
| Entangled Mirror | `getRedstoneSteps`, `setRedstoneSteps` |
| Photon Rider Controller | stations, destination and departure, see [its page](../machines/photon_rider_controller.md) |
