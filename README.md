# Stand on the Letter (Stage 1)

Foundation and host test only. There is no gameplay yet.

## Build
- On GitHub: push these files (including .github/workflows/build.yml), open Actions,
  and download the StandOnLetter artifact. Unzip it to get the JAR.
- On a PC with JDK 25 and Maven: `mvn clean package`. The JAR is in `target/`.

## Install
Upload the JAR to the server's `plugins/` folder and restart.

## Commands
- `/sol info`
- `/sol reload` (sol.admin)
- `/sol probe [size]` (sol.admin). Creates a temporary world, removes and restores every
  block in the area, then deletes the world. Run it with no players who matter online.
  From the console, type it without the slash.

## If the server crashes during a probe
Delete any leftover folder whose name starts with `sol_probe_`.
