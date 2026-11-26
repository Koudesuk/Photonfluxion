---
navigation:
  title: Collision Chamber
  icon: photonfluxion:collision_chamber
  parent: machines.md
  position: 40
item_ids:
  - photonfluxion:collision_chamber
---

# Collision Chamber

<GameScene zoom="2" interactive={true}>
  <Block id="photonfluxion:collision_chamber" x="1" y="1" z="1" />
  <BoxAnnotation min="0 0 0" max="3 3 3" color="transparent" />
</GameScene>

A 3x3x3 generator. The item places the whole structure (it needs a free 3x3x3 space above the block you click);
breaking any part breaks the whole chamber and drops the item once.

## How it generates

* Only **condensed** beams count; weak beams are ignored.
* A beam must hit the **receiver**, the faceted crystal in the upper middle, from any angle. Beams that hit the power
  chassis are blocked; beams that miss the model fly on through the open corners.
* **Every beam collides with all the other beams at once.** The more head-on two beams meet, the more they collide;
  two beams meeting at less than a right angle (too parallel) do not collide with each other.
* A beam cannot collide more photons than it carries, nor more than the other beams send at it, so balanced beams
  work best. Adding a beam never lowers the output, and there is no limit on the number of beams.
* Each collided photon gives **2 FE**, with no upper limit. Details and examples:
  [Photon and Energy Math](../mechanics/calculations.md).
* Condensed beams may only meet in here: two condensed beams that cross anywhere else annihilate each other
  (see [Beams](../mechanics/beams.md)).

## Energy output

The buffer holds 10,000,000 FE. Everything it holds is pushed into the block under the bottom-center connector, and
cables can also pull from the connector itself (no extraction limit). Hover the energy tank in its screen for the
details.

<RecipeFor id="photonfluxion:collision_chamber" />
