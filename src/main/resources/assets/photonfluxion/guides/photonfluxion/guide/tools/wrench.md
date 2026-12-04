---
navigation:
  title: Wrench
  icon: photonfluxion:wrench
  parent: tools.md
  position: 20
item_ids:
  - photonfluxion:wrench
---

# Wrench

<ItemImage id="photonfluxion:wrench" scale="3" />

* **Right-click any machine**: turns it. Collectors turn 90° clockwise; a Condenser's output port turns 90° clockwise
  through
  the four sides, then points up, then down; a Mirror moves its base to the next face. The Collision Chamber cannot
  turn, so its screen opens instead.
* **Shift-right-click any machine**: picks it up into your inventory. Angles, settings, buffered photons and stored energy
  are kept and restored when you place it again.
* **Hold it** (either hand): every light source a [Photon Collector](../machines/photon_collector.md) uses is
  outlined and linked to its collectors with a line, even through walls. **Yellow** means only one collector uses it.
  **Blue** means several collectors share its budget, so each gets less. A light without an outline reaches no
  collector (too far, too dim or blocked). Use it to plan a better layout. With an Iris shader pack enabled, the
  outlines and lines do not show through walls.

The Wrench is in the `c:tools/wrench` tag: wrenches from other mods work on Photonfluxion machines, and this wrench
works on machines of other mods that support the tag.

<RecipeFor id="photonfluxion:wrench" />
