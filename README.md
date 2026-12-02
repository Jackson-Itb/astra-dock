# Astra Dock

Automation addon for Ad Astra on NeoForge 1.21.1. Create is not a dependency. Funnels, fluid pipes, and redstone use the normal block capabilities and neighbor signals.

## Phase 4

Right-click any piece of a launch pad with an empty hand. Type a name, like `Earth 1` or `Moon 2`, and save it.

- The name floats a few blocks above the center, clear of a parked rocket.
- Two pads cannot share a name, even on different planets.
- An empty name clears it. Breaking the pad clears it.
- A rocket sitting on the center does not block this. Click an edge piece.
- Hold an item and the click does something else, so a wrench still works.
- Names are not destinations. Launching still goes nowhere and an empty rocket still explodes.

Phase 3, redstone launch, stays at [v0.3.1](https://github.com/Jackson-Itb/astra-dock/releases/tag/v0.3.1). Phase 2 is [v0.2.1](https://github.com/Jackson-Itb/astra-dock/releases/tag/v0.2.1). Phase 1 is [v0.1.0](https://github.com/Jackson-Itb/astra-dock/releases/tag/v0.1.0).

## Place it

Put the dock within two blocks of a launch pad, beside it. Set a rocket on the center and leave it there. Once the rocket has actually launched, the dock lets go of its cargo and fuel. The countdown can still be running.

Two docks on the same pad share that rocket. Either one can start the countdown.

## Test

Pack: NeoForge 1.21.1, Ad Astra 1.16.26, Create 6.0.10, plus the dependencies those two already need.

1. Craft a Rocket Dock from six steel plates and a hopper, or take one from the Astra Dock tab.
2. Place it next to an unpowered launch pad and set a rocket on the center.
3. Point a funnel at the dock. Cargo goes into the rocket's item grid.
4. Pump Ad Astra fuel into the dock. The rocket's fuel bar fills. No buckets are used.
5. Put a lever on the dock, or run redstone dust into the dock. A lever on another block in the platform does not count, even diagonally. Pulse it. Chat should say the countdown started and that no destination is set. Pulse again to cancel, or let it lift off. The dock does not pass that signal up into the launch pad.
6. Empty your hand and right-click the pad. Name it. The name should hang over the center. Name a second pad the same thing and chat should refuse it.

Break the dock with a pickaxe. It drops itself.

## Not in this build

- No destination picking. A named pad is only a label.
- No dock history screen.
- No change to the lander.

## Build

Java 21.

```
./gradlew build
```

The mod jar is `build/libs/astra_dock-0.4.0.jar`.

A push to `main` builds the jar in GitHub Actions.