# Astra Dock

Automation addon for Ad Astra on NeoForge 1.21.1. Create is not a dependency. Funnels and fluid pipes work because the dock uses the normal item and fluid capabilities.

## Phase 2

The same Rocket Dock now exposes the parked rocket's fuel tank.

- A mechanical pump or fluid pipe against any face of the dock fills that tank. The pipe should open toward the dock the same way it opens toward a basin.
- The rocket still decides which fluids count as fuel. A tier 1 rocket takes Oil or Rocket Fuel, not water. The wrong fluid is refused.
- Pulling from the dock drains the tank.
- Funnels still move only the eight cargo slots. The bucket slots in the rocket GUI are unchanged.
- A fueled rocket sitting on a powered launch pad will start Ad Astra's countdown by itself. Leave the pad unpowered while you load it.

Phase 1, cargo only, is archived at [v0.1.0](https://github.com/Jackson-Itb/astra-dock/releases/tag/v0.1.0).

## Place it

Put the dock within two blocks of a launch pad, beside it. Set a rocket on the center and leave it there. Once the rocket has actually launched, the dock lets go. The countdown can still be running.

Two docks on the same pad share that rocket.

## Test

Pack: NeoForge 1.21.1, Ad Astra 1.16.26, Create 6.0.10, plus the dependencies those two already need.

1. Craft a Rocket Dock from six steel plates and a hopper, or take one from the Astra Dock tab.
2. Place it next to an unpowered launch pad and set a rocket on the center.
3. Point a funnel at the dock. Cargo goes into the rocket's item grid.
4. Pump Ad Astra fuel into the dock. The rocket's fuel bar fills. No buckets are used.

Break the dock with a pickaxe. It drops itself.

## Not in this build

- No destination picking.
- An empty rocket with nobody riding still explodes at atmosphere height. That is Ad Astra.
- No named landing pads.

## Build

Java 21.

```
./gradlew build
```

The mod jar is `build/libs/astra_dock-0.2.1.jar`.

A push to `main` builds the jar in GitHub Actions.
