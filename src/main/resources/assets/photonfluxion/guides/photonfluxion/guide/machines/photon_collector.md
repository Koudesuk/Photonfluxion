---
navigation:
  title: Photon Collector
  icon: photonfluxion:photon_collector
  parent: machines.md
  position: 10
item_ids:
  - photonfluxion:photon_collector
---

# Photon Collector

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_collector" />
</GameScene>

The collector gathers photons from light-emitting blocks around it and stores them in a buffer. Every tick it fires
the buffer content (up to **4,000 Photon/t**) as a **weak beam** straight out of its front face, horizontally.

## Light sources

* A source is any block with a light emission of **8 or more** within a sphere of radius **4** blocks.
* The collector must *see* the source: opaque full blocks in between hide it.
* Blocks in the tag `photonfluxion:light_source_blacklist` never count.
* Each source has a fixed photon budget that is **shared** between all collectors that see it, so packing
  collectors around one lamp does not multiply the light. See [the math](../mechanics/calculations.md).

## Status screen

| Row | Meaning |
| --- | --- |
| Light sources | Visible sources; "shared" when another collector sees them too |
| Collection | Photon/t entering the buffer |
| Buffer | Stored photons (5,000 max) |
| Output | Photon/t sent through the beam |
| Beam | Where the beam ends (received, blocked, out of range...) |

A comparator next to it reads how full its buffer is.

The weak beam reaches **16** blocks. It is harmless by default, and a
[Collision Chamber](collision_chamber.md) ignores weak beams: condense them first.

<RecipeFor id="photonfluxion:photon_collector" />
