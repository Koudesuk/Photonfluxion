---
navigation:
  title: Photon Analyzer
  icon: photonfluxion:photon_analyzer
  parent: machines.md
  position: 60
item_ids:
  - photonfluxion:photon_analyzer
---

# Photon Analyzer

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_analyzer" />
</GameScene>

A terminal that shows one [Collision Chamber](collision_chamber.md) and every machine feeding it in 3D, with the
numbers you need to tune the whole system, and lets you adjust the machines from the same screen. It uses no energy;
its screen animates while the chamber it is linked to is there.

## Linking

1. Use the Photon Analyzer **item** on any part of a Collision Chamber: the item glints and remembers that chamber.
2. Place it (its screen faces you). From then on it analyzes that chamber.

* A linked item used on an analyzer that is already placed hands its link over.
* Shift-right-click in the air clears the item's link.
* A [Wrench](../tools/wrench.md) picks the analyzer up with its link.
* The chamber must be in the same dimension, in a loaded chunk.

## The view

Use the analyzer to open its full-screen view: the system on the left, the numbers on the right.

* **Left-drag** turns the view, **right-drag** moves it, the **wheel** zooms. **Reset view** fits everything in again.
* Beams glow in the [Photon Detector](../tools/photon_detector.md)'s colors (condensed sky blue, weak white-yellow)
  and end in its markers, but stand still. A dim beam delivers nothing right now; a red part is the path a beam would
  have taken if a crossing beam had not annihilated it.
* **Click** a machine or a beam to see its details; hovering shows a short summary.

The system is the chamber, every beam meant for it (it ends in the chamber, or a crossing beam stopped it on the way),
and upstream of those every beam meant for a condenser of the system, with the mirrors and
[Optical Shutters](optical_shutter.md) on the way. A [Photon Releaser](photon_releaser.md) brings the
[Photon Liquefier](photon_liquefier.md) behind it. A beam out of an [Entangled Mirror](entangled_mirror.md) brings the
other mirror and what feeds it, wherever that is (see Tabs below). The analyzer
remembers every machine that has been part of the system: it stays in the view even when its beam no longer
reaches the chamber, so you can pick it and turn it back. A machine is forgotten when it is gone, or when the pair of
Entangled Mirrors it stood behind is parted.

## Tabs

Two Entangled Mirrors in the same dimension and at most 150 blocks apart are shown in one view. If the other mirror is in
**another dimension**, or further away, what feeds it gets a **tab** of its own above the view, named after the place. Tabs
come and go by themselves with the pairs of the system.

* **Click** a tab to turn to it. If there are too many to fit, the **wheel** moves the row.
* Every tab works like the first: turn, move, zoom, pick and adjust. Each keeps its own camera and selection.
* On the right it shows how much light comes in there, and at which mirror it goes on.
* **Go to the other end**, on a picked Entangled Mirror, takes you to the other half of its pair, in whichever tab that is.
* A tab in **red** has its mirror in chunks that are not loaded: no beam can pass, and nothing can be shown until they are.

## The numbers

| | Meaning |
| --- | --- |
| Beam power | Condensed photons entering the chamber (Photon/t) |
| Collided | Photons that collided |
| Collision efficiency | Collided ÷ beam power |
| Transmission loss | Photons the beams of the system sent that never arrived: mirror losses, and whole beams that missed or were annihilated |
| Generation, average | FE/t now, and its average |
| Stability | How steady the FE/t was over the last 10 seconds: 100% is perfectly steady |

For a picked beam: the Photon/t it sends and delivers, its loss, its reflections, how it ends, what it collided in the
chamber, and its **aim margin**: how centered it hits its mirrors and its receiver (100% is dead center). A beam with
a low margin misses after a small turn.

## Adjusting

Pick a machine and the panel shows the rows of its own screen and every control its screen has:

* Mirror, Entangled Mirror, Optical Shutter and Photon Condenser: yaw and pitch steps and Reset; the condenser also its
  redstone mode.
* Photon Collector, Photon Condenser, Photon Releaser, Photon Liquefier, Mirror and Entangled Mirror: **Turn**, the same
  as a wrench.

Adjusting is a **preview**: the machine and its beams change in the view at once (beams that would cross and
annihilate show it, red part included), and the picked beam's numbers
follow (the system totals stay the current state), but the world does not change. **Save** puts the settings on
the machine; **Discard** drops them. Picking something else or pressing Esc with unsaved changes asks first:
Save, Discard, or Keep editing.

You can only adjust machines where you could build: claim protection (FTB Chunks, Open Parties and Claims) applies,
and in adventure mode you can only watch.

<RecipeFor id="photonfluxion:photon_analyzer" />
