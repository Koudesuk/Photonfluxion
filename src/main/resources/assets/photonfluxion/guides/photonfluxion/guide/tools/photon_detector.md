---
navigation:
  title: Photon Detector
  icon: photonfluxion:photon_detector
  parent: tools.md
  position: 10
item_ids:
  - photonfluxion:photon_detector
---

# Photon Detector

<ItemImage id="photonfluxion:photon_detector" scale="3" />

Beams are invisible. While you hold the Detector (in either hand), beams starting within 64 blocks are drawn:
bright cyan for condensed beams, pale for weak ones.

## Without a bound mirror

* **Right-click any machine**: prints its diagnostics in chat.
* **Right-click a Mirror**: binds the mirror. The Detector starts to glint (an enchantment glint).
* **Shift-right-click a Condenser or Mirror**: aims it along your line of sight.

## With a bound mirror

1. **Right-click the beam source**: a Photon Collector, a Photon Condenser or another Mirror.
2. **Shift-right-click the target**: a Mirror, a Photon Condenser, the Collision Chamber or a
   [Photon Activator](../machines/photon_activator.md). For an activator the mirror must sit right behind its back
   face; it is then turned so the beam enters exactly square on.

The bound mirror turns so the beam goes source → mirror → target. A Condenser source turns its output port towards
the mirror too. Nothing moves when it cannot work, and you are told why:

* the Condenser would need more than ±30°;
* a Collector, which only fires straight ahead, misses the mirror;
* the beam would enter a Condenser through its output face;
* the mirror is not right behind the Photon Activator's back face;
* source and target sit in a straight line through the mirror.

The binding stays, so you can pick a new source or target at any time. **Shift-right-click in the air** clears it.

<RecipeFor id="photonfluxion:photon_detector" />
