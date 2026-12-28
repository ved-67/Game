# Final Whistle — World Layout

## World concept

A compact football city designed for short, purposeful travel. The full streamed world is approximately **2,400 m east–west by 1,800 m north–south**. Distances are metres; player movement should feel natural at roughly 4–5 m/s jogging and 6–7 m/s sprinting. A first-time player should discover a visual point of interest every 20–40 seconds.

## Top-down map (north is up)

```
                               N
                               ^
  WEST  <----------------------+---------------------->  EAST

  +---------------------------------------------------------------+
  |       [2 SCHOOL PITCH]             [5 NATIONAL STADIUM]       |
  |       180 x 130 m                  700 x 500 m                |
  |       bell tower                    roof ring / light crown   |
  |          |                               ^                    |
  |   school lane ---- canal walk ---- stadium boulevard          |
  |          |                               |                    |
  |  [1 STREET CAGE] ---- market square ---- [4 CITY STADIUM]     |
  |   120 x 90 m                           500 x 360 m             |
  |   mural / cage lights                  twin floodlight masts   |
  |          \                                  /                |
  |           \------ riverside footpath ------/                 |
  |                         |                                     |
  |                 [3 TRAINING GROUND]                            |
  |                  280 x 200 m                                  |
  |                  tall four-pole floodlight grid               |
  |                                                               |
  +---------------------------------------------------------------+
```

## Venue specification

| Zone | Approx. zone footprint | Landmark / skyline silhouette | Mood and weather | Reason to visit |
|---|---:|---|---|---|
| Street Cage | 260 x 200 m | Tall painted wall mural and a square cage-light frame | Wet night, sodium street lamps, distant traffic | Street tournament, skill challenges, hidden ball collectibles |
| School Pitch | 340 x 250 m | School bell tower and rooftop water tank | Cloudy late afternoon, warm windows | School final, passing drills, student-side quests |
| Training Ground | 480 x 360 m | Four tall floodlight towers and covered training stand | Cool blue night, damp turf | Free Training, shooting drills, practice targets, team trial |
| City Stadium | 700 x 520 m | Twin asymmetrical floodlight masts and oval roof | Blue hour, light drizzle | First club match, local fixtures, supporter plaza |
| National Stadium | 900 x 700 m | Huge illuminated roof ring visible across the city | Clear dramatic night, strong stadium beams | Cup final, winning penalty, endgame flyover |

## Paths and gating

- Street Cage connects to School Pitch via Market Lane.
- School Pitch connects to Training Ground through the Canal Walk.
- Training Ground connects to City Stadium via Riverside Footpath.
- City Stadium connects to National Stadium via Stadium Boulevard.
- A loop road joins the market square, riverside path, and stadium boulevard; it avoids a single dead-end route.
- The next venue landmark must be visible before its access route unlocks. Early gates are environmental story blockers (locked turnstile, event setup, closed service gate), not invisible walls.
- Unlock the next route after the related mission or training objective. Discovered venues can later be reached by fast travel.

## Points of interest

Place a small authored point of interest every 90–160 m along main routes: a view through a fence, a ball behind a stand, a shortcut stair, an old tournament poster, a lit tunnel, a flag or a practice wall. Each POI must be discoverable without a mandatory marker.

## Streaming plan

- Split the city into zone chunks and smaller route chunks. Keep the current venue and adjacent route loaded.
- Begin loading the next chunk before the player reaches its boundary; do not unload the active chunk or the previous chunk until the player is safely beyond it.
- Keep the Training Ground core and its gameplay resources available offline inside the Android package.
- Use shared modular road, fence, wall, light, tree, and bench assets. Instance repeated props; reduce vegetation density by distance.
- Use impostors or low-detail LODs for skyline landmarks. Keep far landmarks readable but cheap.
- Preload the target venue before fast travel. Show a short transition only when streaming cannot finish in time.
- Cache successfully downloaded approved assets in IndexedDB on web or the app cache in Android.

## Map, checkpoints, and progression

- Minimap: player arrow, pitch/venue outline, current objective, checkpoint, discovered landmark icons.
- Full map: five venues, discovered POIs, currently available paths, and locked paths shown as silhouettes.
- Checkpoints: at each venue entrance and before each story mission.
- Fast travel: unlock after visiting the venue once; never interrupt an active match or penalty.
- Save discovery, collectibles and unlocked routes in the versioned local save.

## Lighting and atmosphere

- Street Cage: mixed warm street lamps and cool shop spill; wet asphalt around the fence.
- School: diffuse cloud light with warm interior window light; keep pitch readability.
- Training Ground: neutral floodlight white with a slight cool ambient fill; grass must not glow neon.
- City Stadium: blue-hour sky gradient, strong but bounded floodlight pools and a subtle drizzle option.
- National Stadium: darker sky, bright roof-ring accents, restrained volumetric shafts and flags moving in the wind.

World weather is authored per zone. Transitions between zones should blend rather than visibly pop. Keep the game readable; atmosphere never hides the ball or player.
