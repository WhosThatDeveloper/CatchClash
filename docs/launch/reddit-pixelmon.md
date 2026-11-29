**Title:** I made Catch Clash, a server-side catching contest mod for Pixelmon: live leaderboard, hover-card results and a permanent record book

**Body:**

I wanted something that gets a whole server out catching at the same time, so I made **Catch Clash**. It's a server-side addon for Pixelmon 9.4.2+ on NeoForge 1.21.1, and players don't install anything.

**How it works**

- An admin runs `/catchclash start biggest 20m`, or the schedule starts one by itself, every 90 minutes or at set times, when enough people are online.
- Everyone online is in. A boss bar counts down and shows the leader, the sidebar shows the top five plus your own place, and every catch gets action-bar feedback ("Counted! Gyarados · 3.99 m · new best · 3rd of 7"), or the reason it didn't count.
- There are announcements at the start, at halfway, on lead changes and in the final minute.
- At the end, the results are broadcast, and every Pokémon in them has a **hover card**: dex number, types, level, size and growth, IVs, nature, ball, and who caught it.
- Rewards are any console commands per place, using `{player}`, `{rank}` and `{score}`. `{ball:ultra_ball}` turns into the right Pixelmon ball item.

**Contest types** are JSON files you can edit or add to: biggest catch, best IV total, most catches, most species, highest level and first shiny. Each can be filtered by species, types, level range or legendaries. Six come ready to use, such as "Big Splash" (biggest Water type) and "Shiny Showdown" (the first shiny wins and ends it).

**Fair play:** only thrown-ball captures of wild Pokémon during the contest count, in or out of battle. Pokégive, trades, eggs, fossils, starters and raids never count. A Pokémon that counted once never counts again, even after a release and recatch.

**Records** are saved with the world: the biggest, best-IV and highest-level catch of every species, the best result of every contest, a hall of fame, and history (`/catchclash records`).

The same jar also works with Cobblemon, on NeoForge or Fabric.

Download on Modrinth: https://modrinth.com/mod/catchclash

GitHub (docs, source): https://github.com/WhosThatDeveloper/CatchClash. It's MPL-2.0.

It's an unofficial fan-made addon, not affiliated with or endorsed by the Pixelmon team, Nintendo, Game Freak or The Pokémon Company. Feedback and contest ideas are very welcome!
