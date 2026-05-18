# Mist

Mist is a Fabric client mod intended to grow into a production-grade Minecraft pathfinding and automation system.

## Current scope

- Fabric client mod scaffold for Minecraft 1.21.9.
- Clear package boundaries for commands, pathing, configuration, and utilities.
- `?test` client command that prints mod details in chat without sending the message to the server.
- `?path x y z` client command that plans a walkable path, follows it, renders a particle route, and shows a live HUD.
- Terrain-aware path costs for stairs, slabs, openable passages, water, climbables, and safe drops.

## Structure

```text
src/client/java/com/mist/client
  MistClientMod.java              Client entrypoint
  command/                        Client command framework
  command/impl/                   Concrete command implementations
  config/                         Runtime configuration
  pathing/                        Future pathfinding modules
  util/                           Shared client-side helpers

src/main/java/com/mist
  MistMetadata.java               Central mod constants
```

## Build

Use the Gradle wrapper once generated:

```powershell
.\gradlew.bat build
```

## Commands

```text
?test
?path <x> <y> <z>
?path status
?path stop
?cancel
?resume
?mine <block_id>
?mine status
?mine stop
```
