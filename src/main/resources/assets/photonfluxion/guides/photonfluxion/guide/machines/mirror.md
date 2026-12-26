---
navigation:
  title: Optical Mirror
  icon: photonfluxion:mirror
  parent: machines.md
  position: 30
item_ids:
  - photonfluxion:mirror
---

# Optical Mirror

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:mirror" />
  <Block id="photonfluxion:mirror" x="2" p:facing="north" />
</GameScene>

A mirror reflects beams that hit its reflective front; its back blocks them. Its base attaches to the face you
click, so mirrors work on floors, walls and ceilings. It turns freely in yaw and tilts ±90° in pitch, relative to its
base.

* Every reflection loses **5%** of the flux.
* A beam can be reflected at most **8** times.
* Reflections use up the beam range like any other distance travelled.
* The mirror glides smoothly to a new angle; the beam turns at once.
* A comparator next to it reads how many beams it reflects (up to 15).

## Aiming

* In its screen: step buttons ±15°, ±1° and ±0.1° for yaw and pitch, and Reset.
* With a [Photon Detector](../tools/photon_detector.md) in hand: Shift-right-click the mirror, then right-click the target.
  The beam that hits the mirror now goes there. Without light, right-click the mirror to bind it, right-click the beam
  source, then Shift-right-click the target. The mirror aims itself, and tells you why when it cannot.
* From a computer (CC: Tweaked): `setAngles(yaw, pitch)`; `getRedstoneSteps()` and `setRedstoneSteps(yaw, pitch)`
  for the redstone steps.
* With redstone, see below.

## Redstone

Each axis can follow a redstone signal. In the screen, under **Redstone: degrees per signal level**, set how far yaw
and pitch turn per signal level, from -24° to 24°. The default, 0, ignores redstone.

* For each axis the mirror stands at its own angle **plus signal × step**: with a pitch step of 3°, a full signal of
  15 tilts it 45° further, and signal 0 brings it back. A negative step turns the other way.
* Each axis listens to two opposite sides of the mirror and takes the stronger signal: **pitch** to north and south,
  **yaw** to east and west. On a wall, pitch listens above and below it, yaw to the two sides along the wall.
* Redstone dust only connects to the sides of an axis that has a step.
* Turning the mirror any other way (its screen, a Photon Detector, a computer, a Photon Analyzer) sets the angle it
  stands at now; the signal goes on adding its part from there. A new step moves the mirror at once.
* Reset sets both steps back to 0 too.

<RecipeFor id="photonfluxion:mirror" />
