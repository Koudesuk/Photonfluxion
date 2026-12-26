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

* **Right-click any machine**: turns it. Most machines turn 90° clockwise; a Condenser's output port and the lens of a
  Photon Releaser turn 90° clockwise through the four sides, then point up, then down; a Mirror or Entangled Mirror moves
  its base to the next face. The Collision Chamber, the Photon Rider and the Optical Shutter cannot turn this way:
  their screens open instead, to change them there.
* **Shift-right-click any machine**: picks it up into your inventory. Angles, settings, buffered photons, stored energy,
  Liquid Photon and an Entangled Photon Crystal are kept and restored when you place it again.
* **Hold it** (either hand): every light source a [Photon Collector](../machines/photon_collector.md) uses is
  outlined and linked to its collectors with a line, even through walls. **Yellow** means only one collector uses it.
  **Blue** means several collectors share its budget, so each gets less. A light without an outline reaches no
  collector (too far, too dim or blocked). Use it to plan a better layout. With an Iris shader pack enabled, the
  outlines and lines do not show through walls.

The Wrench is in the `c:tools/wrench` tag: wrenches from other mods work on Photonfluxion machines, and this wrench
works on machines of other mods that support the tag.

<RecipeFor id="photonfluxion:wrench" />
