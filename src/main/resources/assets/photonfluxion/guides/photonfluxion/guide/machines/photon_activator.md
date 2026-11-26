---
navigation:
  title: Photon Activator
  icon: photonfluxion:photon_activator
  parent: machines.md
  position: 50
item_ids:
  - photonfluxion:photon_activator
---

# Photon Activator

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_activator" />
</GameScene>

Activates [Photonium](../photonium.md) in bulk: Inactive Photonium Ingots sit on a turntable inside, four lamps
fire lasers at them, and the ingots slowly light up until they are Photonium Ingots. It needs **FE** and **one
photon beam**, and it works up to 27 ingots at a time.

* When placed, the window faces you, like a furnace.
* It holds 9 stacks of Inactive Photonium Ingots and 9 stacks of Photonium Ingots.
* Each operation turns **up to 27 ingots**; fewer are turned as they are. Ingots that arrive during an operation
  join it, up to 27 per operation.
* It uses **40 FE/t** while it works (20,000 FE buffer, up to 1,000 FE/t in).

## The beam

The beam must enter through the **back** (the side opposite the window), **exactly square on**, and be **alone**:

* A beam that hits any other face, or the back at an angle, stops there like at a wall. Its source keeps its
  photons. A collector or condenser aimed straight at the back, or a mirror at 0°/45°, is square.
* Any beam counts, weak or condensed, if it carries at least **100 Photon/t**. Weaker beams are ignored.
* Two or more beams on the back count as **none** ("Too many beams"). Merge them in a
  [Photon Condenser](photon_condenser.md) first.
* Bouncing the beam off a [Mirror](mirror.md)? Put the mirror right behind the back face and let the
  [Photon Detector](../tools/photon_detector.md) aim it: it turns the mirror so the beam enters exactly square on.

## Speed

Each operation uses **8,000 photons**, and the beam pays for it as fast as it delivers them:

```
time = 8,000 / beam Photon/t        ticks, at least 4 ticks (0.2 s)
```

| Beam | One operation | Ingots per second (27 at a time) |
| --- | --- | --- |
| 100 Photon/t | 4 s | 6.75 |
| 500 Photon/t | 0.8 s | 33.75 |
| 1,000 Photon/t | 0.4 s | 67.5 |
| 2,000 Photon/t or more | 0.2 s | 135 |

One [Photon Collector](photon_collector.md) surrounded by Photonium Blocks reaches roughly 1,200 Photon/t; for full speed,
condense several collectors into one beam. Ingots thrown on the ground in the light take 15 seconds instead.

## Photon buffer

The activator stores up to **20,000 photons**. Photons it does not use go there: everything while it has nothing
to do, and whatever goes over the 0.2 s limit. When the beam is too weak, gone or doubled, the buffer keeps the
operation going at 100 Photon/t (4 s per operation). When the buffer is empty, the operation **pauses**, keeping
its progress until photons come back.

## Faces, pipes and FE

The right side of the screen configures every face. The cross shows the machine as you see it from the front: the
front in the middle, top, bottom, left and right around it, the back at the bottom right. Click a face to change it.

| Items | Color | Pipes may |
| --- | --- | --- |
| None | gray | do nothing |
| Ingredients in | red | insert Inactive Photonium Ingots |
| Results out | blue | extract Photonium Ingots |
| Both | purple | do both |

The FE cross turns energy input on (green) or off for each face. The **back** is the beam input, drawn in the beam's
color in both crosses: it takes neither items nor FE, so no pipe or cable can ever block the beam.

**Eject** pushes the results into the inventories next to every output face. **Pull** takes Inactive Photonium Ingots
from the inventories next to every input face (chests, barrels, other mods' storage; a machine only gives what its own
face outputs). Both work every half second, up to a stack per face.

By default: ingredients in from the **top**, results out at the **bottom**, FE on the **left and right**.

Breaking the activator drops its ingots. A [Wrench](../tools/wrench.md) picks it up with everything inside.

<RecipeFor id="photonfluxion:photon_activator" />
