# Astra Dock

Automation addon for Ad Astra on NeoForge 1.21.1. Create is not a dependency. Funnels, fluid pipes, and redstone use the normal block capabilities and neighbor signals.

## Phase 3

A redstone pulse into the dock starts Ad Astra's 10 second countdown. The launch pad stays unpowered.

- Pulse once to start. Pulse again before liftoff to cancel. Cancelling puts the fuel back. Ad Astra takes the fuel when the countdown starts, not at liftoff.
- A button works. The signal can drop right away. Only a second pulse cancels.
- The dock does not pick a planet. Chat and `latest.log` both say that no destination is set.
- An empty rocket still explodes when it leaves the atmosphere. That explosion means the launch ran. You do not need to ride it to 600 blocks. The countdown message is the check.
- Leave the launch pad unpowered. A powered pad launches on its own.

Phase 2, cargo and fuel, stays at [v0.2.1](https://github.com/Jackson-Itb/astra-dock/releases/tag/v0.2.1). Phase 1, cargo only, is [v0.1.0](https://github.com/Jackson-Itb/astra-dock/releases/tag/v0.1.0).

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

Break the dock with a pickaxe. It drops itself. Docks placed in 0.2.1 keep working. You do not have to replace them.

## Not in this build

- No destination picking.
- No named landing pads.
- No change to the lander.

## Build

Java 21.

```
./gradlew build
```

The mod jar is `build/libs/astra_dock-0.3.1.jar`.

A push to `main` builds the jar in GitHub Actions.