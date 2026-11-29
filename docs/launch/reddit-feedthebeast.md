**Title:** [1.21.1] Catch Clash: a server-side catching-contest mod for Pixelmon and Cobblemon, one jar across NeoForge and Fabric

**Body:**

**Catch Clash** runs timed, server-wide catching contests on Pokémon modpacks. It's server-side only, so it can be added to an existing pack without touching the client.

- **Contests:** biggest catch, best IVs, most catches, most species, highest level, first shiny. Each is defined in JSON with optional filters, and they start by command or on an interval or time-of-day schedule with a minimum player count.
- **HUD:** a boss bar countdown, a per-player sidebar leaderboard, and action-bar feedback. The sidebar is sent as packets per player, so it never touches the world scoreboard, and any sidebar the server already shows is restored afterwards.
- **Results:** broadcast in chat with hover cards, title and sound. Rewards are console commands per place with placeholders (`{player}`, `{rank}`, `{score}`, and a cross-mod `{ball:<id>}`), queued for offline players.
- **Records:** per contest and per species, plus a hall of fame and history, saved as JSON in the world folder.
- **Anti-cheese:** only thrown-ball captures of wild Pokémon count. Each Pokémon UUID can count only once, ever, so release-and-recatch does nothing. Original-trainer checks, a creative-mode toggle, and species and dimension blacklists are included.
- **Permissions:** NeoForge PermissionAPI and the Fabric Permissions API (LuckPerms works), falling back to op levels.

**Platforms:** one merged jar for NeoForge 21.1 (Pixelmon 9.4.2+ or Cobblemon 1.8+) and Fabric (Cobblemon 1.8+). Forge Config API Port is bundled on Fabric, so it's the same `catchclash-server.toml` on both.

Download on Modrinth: https://modrinth.com/mod/catchclash

Source: https://github.com/WhosThatDeveloper/CatchClash. It's MPL-2.0.

It's an unofficial addon, not affiliated with Pixelmon, Cobblemon, Nintendo, Game Freak or The Pokémon Company.
