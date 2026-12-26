---
navigation:
  title: Hard Light Projector
  icon: photonfluxion:hard_light_projector
  parent: machines.md
  position: 90
item_ids:
  - photonfluxion:hard_light_projector
---

# Hard Light Projector

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:hard_light_projector" p:facing="north" />
</GameScene>


Lays a road of hard light ahead of its lens that players and mobs can walk on. It only needs
[Liquid Photon](../liquid_photon.md) and FE.

* The road is 3 blocks wide and up to **32 blocks** long.
* It follows the way a beam from the lens would take: [Optical Mirrors](mirror.md) turn it, sideways and up or down.
  Slopes become steps you can walk, and every mirror gets a platform around it.
* Hold a [Photon Detector](../tools/photon_detector.md) to see where it will go, before the projector has anything to run on.
  It also aims the mirrors along the way for you, the last one at any block you like.
* It only fills air and never replaces anything that is already built. In a claim it is only laid where the owner of the
  projector may build.
* It softens falls onto it.

## Running it

| | Use | Buffer |
| --- | --- | --- |
| Liquid Photon | 1 mB per second for every block of road | 16,000 mB |
| FE | 80 FE/t, however long the road | 10,000 FE, takes up to 1,000 FE/t |

The projector starts once it has enough of both for a second.

Choose in its screen which faces take **Liquid Photon** and which take **FE**: any face but the front. A bucket fills
it too.

## Redstone

The redstone button cycles: *ignored*, *run with signal*, *run without signal*. A signal can lay a bridge when somebody
needs it, and take it away again.

<RecipeFor id="photonfluxion:hard_light_projector" />
