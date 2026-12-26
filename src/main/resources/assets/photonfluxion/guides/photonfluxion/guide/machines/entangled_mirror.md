---
navigation:
  title: Entangled Mirror
  icon: photonfluxion:entangled_mirror
  parent: machines.md
  position: 35
item_ids:
  - photonfluxion:entangled_mirror
  - photonfluxion:entangled_photon_crystal
---

# Entangled Mirror

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:entangled_mirror" />
  <Block id="photonfluxion:entangled_mirror" x="2" p:facing="north" />
</GameScene>


Two Entangled Mirrors share one beam: what hits the front of one leaves the front of the other, at any distance, **even
in another dimension**.

## The crystals

<Row>
  <ItemImage id="photonfluxion:entangled_photon_crystal" scale="2" />
</Row>

Two mirrors are connected while they hold the two **Entangled Photon Crystals** of one pair. Crystals are not crafted:

1. Let two condensed beams cross outside a Collision Chamber, so that they
   [annihilate each other](../mechanics/beams.md).
2. Drop a **Photonium Ingot** and an **Ender Pearl** within 1.5 blocks of the meeting point, and stand back: it burns.
3. The next burst of sparks turns them into the **two crystals of a new pair**.

The tooltip of a crystal names its pair. Right-click a mirror with a crystal to put it in; Shift-right-click with empty
hands to take it out. A Wrench picks the mirror up with its crystal, breaking the mirror drops it.

No crystals form when crossing beams are set not to annihilate in the [configuration](../mechanics/configuration.md).

## The beam

* It leaves straight ahead of the other mirror's front, **5%** weaker.
* From there it reaches as far as the machine that sent it shoots, counted anew: 48 blocks for a powered Condenser.
* Each mirror takes **one beam** at a time. Merge several with a [Photon Condenser](photon_condenser.md) first.
* It works both ways at once: each mirror can take a beam and send the other one's.
* Both mirrors must be in loaded chunks. Without a connected twin a mirror is a wall, and machines that only shine at
  a receiver keep their photons.
* A [Photon Analyzer](photon_analyzer.md) follows the light through the pair and shows what feeds the other mirror, in a
  tab of its own if that one is far away or in another dimension.

## Aiming

It turns like the [Optical Mirror](mirror.md). The angle at which a beam comes in does not change the angle of the beam
that goes out, as long as it hits the front.

A ride with the [Photon Rider](photon_rider.md) ends at an Entangled Mirror: the light goes on, riders do not.

<RecipeFor id="photonfluxion:entangled_mirror" />
