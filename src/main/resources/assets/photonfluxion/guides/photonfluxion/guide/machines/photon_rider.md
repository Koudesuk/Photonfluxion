---
navigation:
  title: Photon Rider
  icon: photonfluxion:photon_rider
  parent: machines.md
  position: 100
item_ids:
  - photonfluxion:photon_rider
---

# Photon Rider

<GameScene zoom="2" interactive={true}>
  <Block id="photonfluxion:photon_rider" x="1" z="1" />
  <BoxAnnotation min="0 0 0" max="3 1 3" color="transparent" />
</GameScene>

A platform, 3x3 and one block high, that sends every player standing on it down the beams to another platform, as a ball
of light.

## Two platforms and a beam

1. **Start**: a platform that touches the [Photon Condenser](photon_condenser.md) the beam leaves. One beside a
   [Mirror](mirror.md) on the way works too.
2. **End**: a platform the beam ends on, or one beside the Mirror or Condenser at its end.
3. Both platforms begin to glow when they are connected.

Then give the platform, or a [Photon Rider Controller](photon_rider_controller.md) beside it, a **redstone pulse**.
Everybody on it leaves at once.

* Rides only go the way the beam goes. For the way back, build a second line.
* The ride follows the whole path: around mirrors and on through the next Condensers until there is a platform.
* Without a controller, riders go to the closest platform that comes next.
* It uses no FE and no photons of the beam.

## Several beams at one platform

Without a controller, a platform picks its beam in this order:

1. one that starts at a Condenser beside it,
2. a condensed one that bounces off a Mirror beside it,
3. a weak one off such a Mirror.

Among equals, the shortest ride wins. Beams that lead to no platform do not count. To go anywhere else, put a
[Photon Rider Controller](photon_rider_controller.md) beside the platform.

## Joining lines at a platform

Where one beam ends on a platform and another one starts beside it, the platform can be a **relay**: riders on their way to
somewhere further cross it and change beams without stopping. With two beams between stations, one each way, you can build
a whole network. Pick the destination with a [Photon Rider Controller](photon_rider_controller.md) at the start; riders
take the shortest way there.

## The ride

* A ride gets from 0 to its full speed of **300 blocks per second** within one second.
* You see it in third person and can look around freely. Several riders form one larger ball.
* Nothing can hurt a rider on the way.

## Long lines

Neither the way nor the stations need to be chunk-loaded: the game remembers every beam and platform as it last saw them.
Load each part of a line at least once after you build or change it.

A Condenser far down such a line may say **Connected (upstream not loaded)**: riders can use its beam, but no photons
arrive until the machines before it are loaded.

A ride never goes through a pair of [Entangled Mirrors](entangled_mirror.md); it stops in front of the mirror.

<RecipeFor id="photonfluxion:photon_rider" />
