---
navigation:
  title: Photon and Energy Math
  icon: photonfluxion:collision_chamber
  parent: mechanics.md
  position: 20
---

# Photon and Energy Math

Every number on this page uses the default configuration (all of them can be changed, see
[Configuration](configuration.md)). Photons travel this way:

```
light sources → collectors → (mirrors) → condensers → (mirrors) → Collision Chamber → FE
```

"Photon/t" means photons per tick (20 ticks = 1 second).

## 1. Light sources

A light source is any block with a light emission `L` of **8 or more**, within **4 blocks** of a collector
(a sphere, measured center to center) and in its line of sight (a full opaque block in between hides it; glass does
not). Each source makes a fixed budget every tick:

```
budget = 0.1 × L²          Photon/t
```

| Light emission L | Examples | Budget |
| --- | --- | --- |
| 15 | glowstone, sea lantern, lantern, lava | 22.5 |
| 14 | torch, end rod | 19.6 |
| 10 | soul torch, soul lantern | 10 |
| 8 | the weakest source that still counts | 6.4 |

A [Photonium Block](../photonium.md) counts **5 times**: 5 × 22.5 = **112.5 Photon/t**.

## 2. Sharing a source between collectors

A source's budget is not copied to every collector that sees it, it is **split** between them, and closer
collectors get a bigger part. First each collector gets a weight from its squared distance `d²` to the source:

```
weight w = 1 − d² / 25
```

| Where the source is | d² | w |
| --- | --- | --- |
| touching a face | 1 | 0.96 |
| touching an edge | 2 | 0.92 |
| two blocks away | 4 | 0.84 |
| four blocks away | 16 | 0.36 |

Then every collector gets its share:

```
share = budget × w / (sum of the weights of every collector that sees the source, at least 1)
```

* **One collector** sees the source: the sum is below 1, so it counts as 1 and the share is `budget × w`.
  A glowstone touching a face gives 22.5 × 0.96 = **21.6**.
* **Two collectors** both touch the same glowstone: the sum is 0.96 + 0.96 = 1.92, so each gets
  22.5 × 0.96 / 1.92 = **11.25**. Together they get exactly the budget, never more.

## 3. Collector

A collector adds up the shares of all its sources, keeps 70% of them and is capped at 2,000:

```
collection = min(2000, 0.7 × sum of its shares)        Photon/t
```

The photons go into a 5,000 photon buffer and leave through the weak beam (up to 4,000 Photon/t) when the beam reaches
a receiver. Fractions of a photon are kept for the next tick.

**Example**: four glowstone touching the faces of one collector, seen by nothing else:
4 × 21.6 = 86.4 of shares, × 0.7 = **60.5 Photon/t**.

**Example**: Photonium Blocks around one collector. They are opaque, so each one hides the blocks behind it, and a
collector sees about 17 of them at most, with weights adding up to about 15.2:
15.2 × 112.5 = 1,710 of shares, × 0.7 ≈ **1,200 Photon/t**.

## 4. Condenser

A condenser adds up every beam that enters it (up to 50,000) and fires 90% of it:

```
output = floor(0.9 × min(50000, total input))        Photon/t
```

**Example**: two collectors from the example above feed one condenser: input about 121, output
floor(0.9 × 121) = **108 Photon/t**. Single ticks can differ by one, because the collectors carry fractions of a
photon over to the next tick.

## 5. Mirrors

Every reflection keeps 95% of the beam (at most 8 reflections):

```
delivered = floor(flux × 0.95ⁿ)        n = number of reflections
```

**Example**: a 108 Photon/t beam bent once delivers floor(102.6) = **102**; bent twice, floor(97.47) = **97**.

## 6. Collision Chamber

Only condensed beams that reach the receiver count; weak beams are ignored. **Every beam collides with all the other
beams at the same time**, so the order in which they arrive never matters. Work it out in four steps.

### Step 1: how head-on two beams meet

Take the angle `θ` between the directions two beams travel in. Their **alignment** is:

```
alignment = (1 − cos θ) / 2
```

| How they meet | θ | Alignment |
| --- | --- | --- |
| head-on (opposite directions) | 180° | 1 |
| at a wide angle | 135° | 0.85 |
| at a wide angle | 120° | 0.75 |
| at a right angle | 90° | 0.5 |
| closer than a right angle | under 90° | under 0.5: **these two do not collide** |

### Step 2: what comes at each beam

For each beam, add up what every other beam sends at it:

```
oncoming(A) = sum over every other beam B of: photons of B × alignment(A, B)
```

Leave out the pairs with an alignment under 0.5.

### Step 3: what each beam collides

A beam cannot collide more photons than it carries, nor more than come at it:

```
collided(A) = min(photons of A, oncoming(A))
```

### Step 4: add it up

```
collided photons = collided(first beam) + collided(second beam) + ...
FE/t = floor(collided photons) × 2          no upper limit
```

### Examples

**Two equal beams, head-on.** A and B carry 100 Photon/t each.

* oncoming(A) = 100 × 1 = 100, so collided(A) = min(100, 100) = 100. B is the same: 100.
* 200 collided photons, **400 FE/t**.

**Two equal beams at a right angle.** Same beams, meeting at 90°.

* oncoming(A) = 100 × 0.5 = 50, so collided(A) = min(100, 50) = 50. B is the same: 50.
* 100 collided photons, **200 FE/t**.

**Two unequal beams, head-on.** A carries 100, B carries 40.

* oncoming(A) = 40 × 1 = 40, so collided(A) = min(100, 40) = 40.
* oncoming(B) = 100 × 1 = 100, so collided(B) = min(40, 100) = 40.
* 80 collided photons, **160 FE/t**. The weaker beam holds the stronger one back: 60 of A's photons find nothing
  to hit. Keep your beams balanced.

**A third beam joins.** A and B carry 100 each and meet head-on; C carries 100 and comes from above, at a right angle
to both.

* oncoming(A) = 100 × 1 (from B) + 100 × 0.5 (from C) = 150, so collided(A) = min(100, 150) = 100. B is the same: 100.
* oncoming(C) = 100 × 0.5 (from A) + 100 × 0.5 (from B) = 100, so collided(C) = min(100, 100) = 100.
* 300 collided photons, **600 FE/t**: C collides with both other beams, and adds 200 FE/t to the 400 FE/t of A and B.

**A real setup.** Two 108 Photon/t condenser beams; one of them is bent once by a mirror and arrives with 102.

* Head-on: collided = min(108, 102 × 1) + min(102, 108 × 1) = 102 + 102 = 204, so **408 FE/t**.
* At a right angle: collided = min(108, 102 × 0.5) + min(102, 108 × 0.5) = 51 + 54 = 105, so **210 FE/t**.

### Good to know

* Collided photons can never exceed the photons that came in, so FE/t is at most 2 × the total input.
* A beam is used in full once what comes at it is at least what it carries: one equal beam head-on, or two equal
  beams at right angles to it, and so on.
* Adding a beam never lowers the output.
* There is no limit on the number of beams (`maxBeams` in the configuration, 0 = no limit).
* Condensed beams may only meet inside the chamber: two condensed beams that cross anywhere else annihilate each
  other (see [Beams](beams.md)).

## 7. Powering condensers

A powered condenser costs 20 FE/t and quadruples its range, from 12 to 48 blocks. The two powered condensers of the
head-on example above use 40 FE/t of its 408 FE/t.

## 8. Large plants

The caps only matter at scale: a collector gathers at most 2,000 Photon/t and a condenser takes at most 50,000 Photon/t,
so one fully fed condenser fires **45,000 Photon/t**. Two such beams head-on collide
min(45,000, 45,000) × 2 = 90,000 photons: **180,000 FE/t**. A chamber takes any number of beams.

**Example: 1,000,000 FE/t** with 2 chambers and 12 full condensers, 6 per chamber in 3 head-on pairs. Every beam then
has at least its own 45,000 photons coming at it, so each collides in full: 6 × 45,000 = 270,000 collided photons,
540,000 FE/t per chamber, **1,080,000 FE/t** for both.

## 9. Photon Activator

A [Photon Activator](../machines/photon_activator.md) takes one beam of at least 100 Photon/t through its back and
spends it on operations of **8,000 photons** times the recipe's cost each (1 for Photonium, 0.25 for Optical Glass),
each turning up to 27 items:

```
time = max(4, 8,000 × cost / flux)        ticks
```

**Example**: the 1,200 Photon/t collector from section 3, aimed straight at the back: 8,000 / 1,200 = 6.7, so an
operation ends in its 7th tick, **0.35 s** for 27 ingots. Beams above 2,000 Photon/t hit the 4 tick limit;
the photons beyond it fill the activator's 20,000 photon buffer, which keeps it working at 100 Photon/t (4 s per
operation) while the beam is missing.

## 10. Liquid Photon

1 mB of [Liquid Photon](../liquid_photon.md) is worth 100 photons. Each way keeps 95%:

```
liquefying:  mB      = photons × 0.95 / 100
restoring:   photons = mB × 100 × 0.95
```

There and back keeps 0.95 × 0.95 = **90.25%**. Parts of a mB are kept for the next tick, not lost.

**Example**: a [Photon Liquefier](../machines/photon_liquefier.md) takes 1,200 Photon/t from a collector. It
makes 11.4 mB/t and fills its 16,000 mB tank in about 70 seconds, using 2,000 FE/t. The full tank gives back 1,520,000
photons: a [Photon Releaser](../machines/photon_releaser.md) sends out up to 4,000 Photon/t of them.

## 11. Entangled Mirrors

What leaves the other [Entangled Mirror](../machines/entangled_mirror.md) is 95% of what arrives at the first one:

```
sent on = floor(arriving × 0.95)        Photon/t
```

Mirrors on either side count as in section 5.
