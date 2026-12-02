# Astra Dock

Phase 1 of an Ad Astra automation addon for NeoForge 1.21.1.

The Rocket Dock exposes the cargo inventory of a parked Ad Astra rocket. Create funnels, chutes, and any other block that uses NeoForge's item capability can insert and extract through the dock. This mod does not depend on Create, and it does not change how rockets launch or land.

## What it does

- Place a Rocket Dock within two blocks of a launch pad. Beside the pad is the intended spot.
- Put a rocket on the pad and leave it there. The countdown can be running. Once the rocket has actually launched, the dock lets go of it.
- Funnels pointed at the dock move the eight cargo slots. Those are the slots in the rocket GUI that are not the fuel bucket input and the empty-bucket output.
- Fuel is untouched on purpose, so a funnel cannot pull the fuel bucket out.
- Two docks next to the same pad share that rocket's cargo.

## What it does not do yet

- It does not pick a destination.
- It does not stop an empty rocket from exploding at atmosphere height. Ad Astra does that when nobody is riding.
- It does not land a rocket on a named pad.

## Test

Pack: NeoForge 1.21.1, Ad Astra 1.16.26, Create 6.0.10, plus the dependencies those two already need.

1. Craft a Rocket Dock from six steel plates and a hopper. It is also in the Astra Dock creative tab.
2. Place it next to a launch pad and set a rocket on the center block.
3. Point an andesite funnel or chute at any face of the dock.
4. Open the rocket. Items should show up in the cargo grid, not the fuel slots.
5. A funnel pulling from the dock should take those items back out.

Break the dock with a pickaxe. It drops itself.

## Build

Java 21.

```
./gradlew build
```

The mod jar is `build/libs/astra_dock-0.1.0.jar`. Do not use the `-sources` or `-dev` jars if Gradle also emits those.

A push to `main` also builds the jar in GitHub Actions.
