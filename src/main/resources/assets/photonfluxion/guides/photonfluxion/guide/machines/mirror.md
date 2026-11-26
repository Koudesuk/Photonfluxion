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

## Aiming

* In its screen: step buttons ±15°, ±1° and ±0.1° for yaw and pitch, and Reset.
* With a [Photon Detector](../tools/photon_detector.md) in hand: right-click the mirror to bind it, right-click the
  beam source, then Shift-right-click the target. The mirror aims itself, and tells you why when it cannot.
* From a computer (CC: Tweaked): `setAngles(yaw, pitch)`.

<RecipeFor id="photonfluxion:mirror" />
