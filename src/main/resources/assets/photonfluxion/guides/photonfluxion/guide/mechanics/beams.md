---
navigation:
  title: Beams
  icon: photonfluxion:mirror
  parent: mechanics.md
  position: 10
---

# Beams

A beam is a straight ray traced through the world every 2 ticks, so changes are noticed almost at once.

## What stops a beam

* Any block with a collision shape stops it, at the exact shape (a slab only blocks its own half).
  **Glass blocks beams too.**
* Blocks without collision (air, plants, torches...) let it through.
* [Optical Glass](../optical_glass.md) lets it through without any loss, like every block in the tag
  `photonfluxion:beam_transparent` (only Optical Glass by default; a hook for modpacks).
* An [Optical Shutter](../machines/optical_shutter.md) stops it, unless it has a redstone signal and it faces the
  beam; then it lets the beam through without loss.
* Unloaded chunks stop it.
* Another condensed beam, outside a Collision Chamber: see *Crossing beams* below.

## Range

| Beam | Range |
| --- | --- |
| Weak (Collector, Photon Releaser) | 16 blocks |
| Condensed, unpowered | 12 blocks |
| Condensed, powered | 48 blocks |
| Out of an [Entangled Mirror](../machines/entangled_mirror.md) | that of the machine that sent the beam, counted anew |

The range is the total length of the path, reflections included.

## Reflections

A mirror reflects beams hitting its front and blocks beams hitting its back. Each reflection keeps 95% of the
flux, and at most 8 reflections are allowed. An [Entangled Mirror](../machines/entangled_mirror.md) does not reflect: it
passes the beam on to its twin, which also keeps 95%.

## Crossing beams

Condensed beams may only meet inside a [Collision Chamber](../machines/collision_chamber.md). When two condensed
beams touch anywhere else, at any angle, they **annihilate** each other:

* Both beams end at the meeting point. Whatever lies further along either beam (mirrors, condensers, a chamber)
  gets nothing from it.
* The meeting point throws sparks that burn living things within **1.5 blocks**: 4 damage and 4 seconds of fire
  every **2 seconds**, each time with a bursting sound. While the beams cross, the point crackles like a fire.
* A Photonium Ingot and an Ender Pearl dropped there become two
  [Entangled Photon Crystals](../machines/entangled_mirror.md) at the next burst.
* The [Photon Detector](../tools/photon_detector.md) shows where each beam ends (a white-violet star), and its diagnostics say
  "Annihilated by a crossing beam".

Two beams touch when their centers pass within 0.12 blocks of each other, which is when you see them touch. These
are not crossings:

* Weak beams: they cross any beam freely.
* Beams that only touch inside a mirror, a condenser or a Collision Chamber. Several beams may share one, but
  if they touch before they get in, they annihilate like any others.
* Beams that meet inside a Collision Chamber: that is a proper collision.

Only the first crossing along each beam counts: a beam that already ended never reaches the crossings further on.

## Danger

Condensed beams burn living things they cross: **4 damage** every 10 ticks and 4 seconds of fire, and so do the
sparks where two of them annihilate, every 2 seconds. Weak beams are harmless. Inside a claim (FTB Chunks or Open Parties and Claims)
a beam only hurts entities when the player who placed the machine has access to that claim. All of this is
configurable, including whether crossing beams annihilate at all.
