---
navigation:
  title: Liquid Photon
  icon: photonfluxion:liquid_photon_bucket
  parent: index.md
  position: 17
item_ids:
  - photonfluxion:liquid_photon_bucket
---

# Liquid Photon

<Row>
  <ItemImage id="photonfluxion:liquid_photon_bucket" scale="2" />
</Row>

Photons you can store in tanks and send through pipes. **1 mB holds 100 photons**, so a bucket holds 100,000.

1. A [Photon Liquefier](machines/photon_liquefier.md) makes it from photon beams, using FE.
2. A [Photon Releaser](machines/photon_releaser.md) turns it back into a beam, wherever you need one.
3. A [Hard Light Projector](machines/hard_light_projector.md) makes a solid road of it.

No step makes photons out of nothing: every conversion loses some, see
[Photon and Energy Math](mechanics/calculations.md).

## Poured into the world

Liquid Photon does not last in the open. Poured out of a bucket it sinks and dims until it is gone after 5 seconds. It
never spreads, and a bucket cannot take it back: **those photons are lost**.

Players and creatures that touch it get **Glowing and Night Vision for one minute**.
