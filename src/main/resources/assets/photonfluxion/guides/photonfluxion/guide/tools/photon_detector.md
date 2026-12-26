---
navigation:
  title: Photon Detector
  icon: photonfluxion:photon_detector
  parent: tools.md
  position: 10
item_ids:
  - photonfluxion:photon_detector
---

# Photon Detector

<ItemImage id="photonfluxion:photon_detector" scale="3" />

Beams are invisible. While you hold the Detector (in either hand), beams starting within 64 blocks are drawn.
Condensed beams glow sky blue around a white core, with pulses running along them; weak beams are a faint warm line
with white-yellow sparks drifting along it. The more photons a beam carries, the brighter it glows and the more sparks
it carries. A beam that carries nothing right now is only a dim line: a guide for aiming.

Where a beam ends, a marker tells how:

| Marker | The beam |
| --- | --- |
| A soft glow in its colors | is received by a machine |
| A red cross | is wasted: blocked, out of range, in an unloaded chunk or reflected too often |
| A flickering white-violet star | was annihilated by a crossing condensed beam |

The way of a [hard light road](../machines/hard_light_projector.md) is drawn in pale gold, with pulses running the way it
goes: dimmer before there is a road, so you can aim the projector and its mirrors first.

## Inspecting and binding

* **Right-click any machine**: prints its diagnostics in chat.
* **Shift-right-click a Condenser, Mirror, [Entangled Mirror](../machines/entangled_mirror.md) or
  [Optical Shutter](../machines/optical_shutter.md)**: binds it, to point it at a target.
* **Right-click an Optical Mirror**: binds the mirror, to pick its source and its target.

While a machine is bound, the Detector has an enchantment glint. Once the machine is aimed, the binding is cleared.
When aiming fails it stays, so you can pick another target. **Shift-right-click in the air** clears it.

## Pointing a machine at a target

**Shift-right-click** the machine to bind it, then **right-click the target**. Any block will do:

* a **Condenser** turns its output port to the target;
* an **Entangled Mirror** turns its front to the target;
* an **Optical Shutter** turns its frame to the target;
* a **Mirror** sends the beam that hits it now to the target.

A machine that takes beams is hit where it takes them, any other block in the middle of the side you click.

An Entangled Mirror and an Optical Shutter can also be pointed at the machine a beam comes from.

A Mirror turns all its beams together, so it can only aim one of them. When **several beams** hit it, the Detector asks for
the source first: right-click the machine or mirror that your beam comes from, then the target. The others turn with it.

The way of a hard light road counts as a beam, even while its projector has nothing to run on.

## Aiming a mirror without light

When no beam hits the mirror yet, or its source has to turn as well, **right-click** the mirror to bind it. Then:

1. **Right-click the beam source**: a Photon Collector, a Photon Condenser, a
   [Photon Releaser](../machines/photon_releaser.md), a [Hard Light Projector](../machines/hard_light_projector.md),
   another Mirror or an Entangled Mirror.
2. **Shift-right-click the target**: any block. For a [Photon Activator](../machines/photon_activator.md) the mirror must
   sit right behind its back face; it is then turned so the beam enters exactly square on.

The bound mirror turns so the beam goes source → mirror → target. A Condenser source turns its output port towards
the mirror too, and an Entangled Mirror source its front.

## When it does not work

Nothing moves, and you are told why:

* the Condenser would need more than ±30°;
* no beam hits the Mirror, or several do and you have not picked one;
* a Collector, Releaser or Hard Light Projector, which only fire straight ahead, misses the mirror;
* the beam would enter a Condenser through its output face;
* the machine is not right behind the Photon Activator's back face;
* the beam would hit the back of an Entangled Mirror;
* the Photon Liquefier takes no beam on that side;
* the machine touches the Photon Rider: beams that start there pass through the platform;
* source and target sit in a straight line through the mirror.

<RecipeFor id="photonfluxion:photon_detector" />
