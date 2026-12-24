# Stand on the Letter (Stage 2)

Lobby, join NPC, queue and countdown. Matches start in Stage 3.

## Upgrade from Stage 1
1. Replace the old JAR in `plugins/` with StandOnLetter-0.2.0.jar.
2. In `plugins/StandOnLetter/config.yml`, set `world.size` to 96 (an existing file is not overwritten).
3. Restart.

## Set up the lobby (in game, as an operator)
1. Stand at the spawn point and run `/sol setlobby`.
2. Stand where the villager should be and run `/sol setnpc`.

The whole world containing the lobby is protected. Admins in creative mode can still build.

## Commands
join, leave, info (everyone); start, stop (sol.moderator);
forcestart, setlobby, setnpc, reload, probe (sol.admin)
