---
navigation:
  title: Photon Condenser
  icon: photonfluxion:photon_condenser
  parent: machines.md
  position: 20
item_ids:
  - photonfluxion:photon_condenser
---

# Photon Condenser

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_condenser" />
  <Block id="photonfluxion:photon_condenser" x="2" p:facing="up" />
</GameScene>

The spherical condenser merges every beam that enters it from **any side except its output port** into one
**condensed beam** that leaves the steerable output port.

* When placed, the output port points **where you look**, up and down included. Look straight ahead for a
  sideways output port. A [Wrench](../tools/wrench.md) turns it later.
* Output = 90% of the input; the input is capped at **50,000 Photon/t**.
* It turns up to **±30°** in yaw and pitch around the output port. Use the step buttons in its screen (±15°,
  ±1° and ±0.1°), or let a [Photon Detector](../tools/photon_detector.md) point it: Shift-right-click the
  Condenser, then right-click the target.
* A beam hitting the output port is blocked.

## FE is optional

| Mode | Beam range | Cost |
| --- | --- | --- |
| Unpowered | 12 blocks | nothing |
| Powered | 48 blocks | 20 FE/t while firing |

FE can be inserted on every side except the output port (up to 1,000 FE/t, 20,000 FE buffer). The energy tank in the
screen shows the buffer; hover it for the details.

## Redstone

The redstone button cycles: *ignored*, *run with signal*, *run without signal*.

<RecipeFor id="photonfluxion:photon_condenser" />
