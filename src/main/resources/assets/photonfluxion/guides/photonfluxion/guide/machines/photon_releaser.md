---
navigation:
  title: Photon Releaser
  icon: photonfluxion:photon_releaser
  parent: machines.md
  position: 80
item_ids:
  - photonfluxion:photon_releaser
---

# Photon Releaser

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_releaser" p:facing="north" />
  <Block id="photonfluxion:photon_releaser" x="2" p:facing="up" />
</GameScene>


Turns [Liquid Photon](../liquid_photon.md) into a **weak beam** that reaches 16 blocks. It needs no FE.

Its lens fires straight ahead, and only its **back**, right opposite the lens, takes anything in:

* photons from a restoring [Photon Liquefier](photon_liquefier.md) it is attached to, with its back on one of the
  output faces;
* Liquid Photon from a pipe of any mod. It restores the liquid itself, with the same 5% loss.

Placed on a block, it points away from that block, so its back always touches what you clicked. A
[Wrench](../tools/wrench.md) turns it any way you like.

* The output is up to **4,000 Photon/t**. Set a lower limit in its screen to make the liquid last.
* It holds up to 100,000 photons, and spends them **only while something takes the beam**.

## Redstone

The redstone button cycles: *ignored*, *run with signal*, *run without signal*. While it is stopped it sends nothing,
keeps its photons and still takes in what fits.

## What the beam can do

The beam is weak: it cannot collide in a [Collision Chamber](collision_chamber.md) until a
[Photon Condenser](photon_condenser.md) has condensed it.

<RecipeFor id="photonfluxion:photon_releaser" />
