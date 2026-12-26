---
navigation:
  title: Photon Rider Controller
  icon: photonfluxion:photon_rider_controller
  parent: machines.md
  position: 110
item_ids:
  - photonfluxion:photon_rider_controller
---

# Photon Rider Controller

<GameScene zoom="4" interactive={true}>
  <Block id="photonfluxion:photon_rider_controller" p:facing="north" />
</GameScene>


Turns a [Photon Rider](photon_rider.md) into a station: it names the platform and picks where riders go. Place it so
that it **touches the platform**; its screen faces you.

* **Station name**: up to 32 characters. The other stations show it in their lists.
* **Destination**: every platform the beams lead to, the nearest first, with its distance. Riders take the shortest way
  and do not stop. **Next station (automatic)** does the same as a platform without a controller.
* **Sort**: opens a second screen to put the stations in an order of your own. Drag them, or use the arrows at the end of
  each row; **Nearest first** undoes it. All controllers in the same dimension share this order.
* **Depart** sends off everybody on the platform. So does a redstone pulse to the controller or to the platform.

The destination stays until you change it. When no beams lead there any more, everybody stays on the platform and the
status says so.

* Several controllers can stand beside one platform, one for each destination. A pulse to a controller sends riders where
  that one says. A pulse to the platform itself follows only one of them, so use the controllers there.
* Riders only travel **with** the beam. A station behind this one is in the list only if other beams lead back to it.
* A Wrench picks the controller up with its destination; the platform keeps its name.
* Without the controller, the platform goes back to its default.

## From a computer

With CC: Tweaked the controller is a peripheral, `photonfluxion_rider_controller`:

| Function | What it does |
| --- | --- |
| `getStations()` | every station in reach: `x`, `y`, `z`, `name`, `distance` |
| `getStationName()`, `setStationName(name)` | the name of this station |
| `getDestination()` | the destination, or `nil` for the next station |
| `setDestination(name)`, `setDestination(x, y, z)` | goes to the nearest station of that name, or to the one there |
| `clearDestination()` | goes to the next station |
| `getRiders()` | players on the platform |
| `depart()` | sends them off and returns how many left |

Lua programs cannot hold every character, Chinese ones for example. Pick a station with such a name by its
coordinates.

<RecipeFor id="photonfluxion:photon_rider_controller" />
