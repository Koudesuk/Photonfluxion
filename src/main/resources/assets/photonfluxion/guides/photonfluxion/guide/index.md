---
navigation:
  title: Photonfluxion
  icon: photonfluxion:photon_condenser
  position: 0
---

# Photonfluxion

<Row>
  <ItemImage id="photonfluxion:photon_collector" scale="2" />
  <ItemImage id="photonfluxion:photon_condenser" scale="2" />
  <ItemImage id="photonfluxion:mirror" scale="2" />
  <ItemImage id="photonfluxion:collision_chamber" scale="2" />
</Row>

*Gather photons. Converge power.*

Photonfluxion turns light into energy. Every light-emitting block gives off photons.
Machines catch them, focus them into beams, steer the beams with mirrors and finally smash beams into
each other to release Forge Energy (FE).

## The chain

Everything is built from [Photonium](photonium.md), iron activated by light.

1. [Photon Collector](machines/photon_collector.md): gathers photons from nearby light sources and fires a **weak beam**.
2. [Photon Condenser](machines/photon_condenser.md): merges incoming beams into one steerable **condensed beam**.
3. [Optical Mirror](machines/mirror.md): bends beams in any direction.
4. [Collision Chamber](machines/collision_chamber.md): collides two or more condensed beams and generates **FE**.

Once the light flows, a [Photon Activator](machines/photon_activator.md) uses a beam and FE to activate Photonium in
bulk, with pipes, and to make [Optical Glass](optical_glass.md), which beams cross without loss. To tune a whole
generator, a [Photon Analyzer](machines/photon_analyzer.md) shows one Collision
Chamber and every machine feeding it in 3D, with the numbers, and adjusts them from the same screen.

## More to do with light

* Store photons: a [Photon Liquefier](machines/photon_liquefier.md) turns beams into [Liquid Photon](liquid_photon.md)
  for tanks and pipes, and a [Photon Releaser](machines/photon_releaser.md) turns it back into a beam.
* Let a beam pass or stop it with redstone: [Optical Shutter](machines/optical_shutter.md).
* Send a beam anywhere: [Entangled Mirror](machines/entangled_mirror.md).
* Walk on light: [Hard Light Projector](machines/hard_light_projector.md).
* Travel on a beam: [Photon Rider](machines/photon_rider.md), with a
  [Photon Rider Controller](machines/photon_rider_controller.md) to choose the station.

## Tools

Beams are invisible. Hold a [Photon Detector](tools/photon_detector.md) to see them; it can also aim mirrors for you.
The [Wrench](tools/wrench.md) turns machines and picks them up without breaking them.

## Where to go next

* [Getting Started](getting_started.md): your first working generator, step by step.
* [Beams](mechanics/beams.md): range, obstacles, reflections and danger.
* [Photon and Energy Math](mechanics/calculations.md): exactly how much you get, with worked examples.
* [Configuration and Compatibility](mechanics/configuration.md).
