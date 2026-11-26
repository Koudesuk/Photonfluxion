---
navigation:
  title: Photonium
  icon: photonfluxion:photonium_ingot
  parent: index.md
  position: 15
item_ids:
  - photonfluxion:inactive_photonium_ingot
  - photonfluxion:photonium_ingot
  - photonfluxion:photonium_block
---

# Photonium

<Row>
  <ItemImage id="photonfluxion:inactive_photonium_ingot" scale="2" />
  <ItemImage id="photonfluxion:photonium_ingot" scale="2" />
  <ItemImage id="photonfluxion:photonium_block" scale="2" />
</Row>

Photonium is the metal every Photonfluxion machine is built from: iron that has soaked up light.

## 1. Inactive Photonium Ingot

<RecipesFor id="photonfluxion:inactive_photonium_ingot" />

Iron with glowstone dust, or with an amethyst shard if you have not reached the Nether yet. The Photon Detector
and the Wrench are made from it directly.

## 2. Activate it with light

**Throw** Inactive Photonium Ingots on the ground in bright light. After **15 seconds** the whole stack turns into
Photonium Ingots. Bright light can be:

* **direct sunlight**: open sky, daytime, no rain; or
* **right next to a level 15 light source**: glowstone, sea lanterns, lanterns, lava, shroomlights...
  (light level 14 or more where the ingot lies).

Sparkles show that it is charging. If it leaves the light, it starts over.

To activate them in bulk and with pipes, use a [Photon Activator](machines/photon_activator.md): a photon beam and
FE turn up to 27 ingots at a time, in as little as 0.2 seconds.

## 3. Photonium Block

<RecipeFor id="photonfluxion:photonium_block" />

Made from nine ingots, the block:

* glows at light level 15, so it can activate ingots itself;
* is a much stronger light source for Photon Collectors: its photon budget is **5 times** that of glowstone
  (see [Photon and Energy Math](mechanics/calculations.md));
* works as a beacon base;
* gives a short **redstone pulse every 2.5 seconds** on every side.

The budget multiplier, the pulse and its interval can all be changed in the [configuration](mechanics/configuration.md).
