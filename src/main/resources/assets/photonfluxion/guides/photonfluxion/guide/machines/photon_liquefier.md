---
navigation:
  title: Photon Liquefier
  icon: photonfluxion:photon_liquefier
  parent: machines.md
  position: 70
item_ids:
  - photonfluxion:photon_liquefier
---

# Photon Liquefier

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_liquefier" p:facing="north" />
</GameScene>


Turns photon beams into [Liquid Photon](../liquid_photon.md), or Liquid Photon back into photons. The two buttons in its
screen choose the mode; the liquid in its tank stays when you switch.

| Mode | In | Out | FE |
| --- | --- | --- | --- |
| Liquefy (cyan) | photon beams, weak or condensed | Liquid Photon | 2,000 FE/t |
| Restore (gold) | Liquid Photon | photons for a [Photon Releaser](photon_releaser.md) | none |

* Each way keeps **95%** of the photons, and converts up to 50,000 Photon/t.
* The tank holds 16,000 mB, the FE buffer 40,000 FE, and it takes up to 4,000 FE/t.
* Use a bucket on it to fill or empty the tank.
* A comparator next to it reads how much Liquid Photon the tank holds.

## Restoring

The Liquefier has no beam of its own. Attach the **back** of a Photon Releaser to one of its output faces: the Releaser
stores the photons and shines them out. Several Releasers share the photons evenly.

## Faces

In its screen, click a face of the red cross to open or close it as an **input** and of the blue cross as an
**output**. The faces turn with the machine.

* Inputs can be the front, back, left and right, never the top or bottom. They take beams while liquefying and
  Liquid Photon from pipes while restoring.
* Outputs can be any face. Pipes take Liquid Photon out there; Releasers attach there while it restores.
* The **Eject** button pushes Liquid Photon into the blocks at the output faces while it liquefies. It is off at first.

<RecipeFor id="photonfluxion:photon_liquefier" />
