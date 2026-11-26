---
navigation:
  title: Getting Started
  icon: photonfluxion:guide_book
  parent: index.md
  position: 10
---

# Getting Started

This walks you through the smallest setup that makes energy: collectors, two condensers and one
Collision Chamber. Craft a [Photon Detector](tools/photon_detector.md) first, so you can see the beams you build.

<RecipeFor id="photonfluxion:photon_detector" />

## 0. Make Photonium

Every machine is built from [Photonium](photonium.md). Craft Inactive Photonium Ingots from iron and glowstone
dust (or an amethyst shard), then throw them on the ground in sunlight (or right next to glowstone) for 15 seconds to activate them.

## 1. Catch the light

Place a [Photon Collector](machines/photon_collector.md) next to bright light sources (glowstone, sea lanterns,
lanterns, shroomlights...). The more and the closer the sources, the more photons it gathers. Its front is the
side facing you when you place it: the weak beam leaves there, straight ahead.

## 2. Condense

Put a [Photon Condenser](machines/photon_condenser.md) in front of the collector, in the path of its beam. The beam
may enter the condenser from any side except the one with its output port. The output port points where you
look when you place it, so it can also face up or down. Several collectors can feed the same condenser.

## 3. Collide

Build a [Collision Chamber](machines/collision_chamber.md): one item places the whole 3x3x3 structure. Point two
condensed beams at it from opposite sides. Head-on collisions give the most energy; beams that are too
parallel do not collide at all, and every extra beam collides with all the others. Keep condensed beams apart on their
way there: two that cross outside the chamber annihilate each other.

Use [Mirrors](machines/mirror.md) to bring the beams around. The Detector can aim mirrors for you: bind a mirror,
pick the source and the target, done.

## 4. Take the power

The chamber pushes FE into the block under its bottom-center connector (the block below the structure), and cables
can also pull from the connector itself.

## 5. Optional: power the condensers

A condenser works without FE, but its beam only reaches 12 blocks. Feed it FE (20 FE/t) and the beam reaches
48 blocks.
