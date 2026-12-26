---
navigation:
  title: Optical Shutter
  icon: photonfluxion:optical_shutter
  parent: machines.md
  position: 37
item_ids:
  - photonfluxion:optical_shutter
---

# Optical Shutter

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:optical_shutter" />
</GameScene>


A gate in the path of a beam that redstone opens and closes.

* **With a redstone signal** the iris is open and beams pass, weak or condensed, **without any loss**.
* **Without a signal** it is closed and stops them.

## Aligning

The Shutter turns freely, up, down and sideways, and has to face the beam: a beam that comes in too tilted, or too far
from the middle, is blocked even when the Shutter is open. The opening is half a block wide.

* Placed in the path of a beam, it aligns itself.
* **Align to beam** in its screen does so again at any time.
* The step buttons (±15°, ±1° and ±0.1°) set the angles by hand.

Its status says whether a blocked beam only needs the frame turned, or misses the opening. In that case move the
Shutter, or the beam.

<RecipeFor id="photonfluxion:optical_shutter" />
