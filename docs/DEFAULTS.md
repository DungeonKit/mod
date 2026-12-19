# Default settings

This is what you get if you install DungeonKit and never open `/dk`. Features that most dungeon players would otherwise install
another mod for start **on**. Features that are niche, noisy or a matter of taste start **off**, and so do panels that don't fit
next to the others at GUI scale 4. Every panel starts in the default column, anchored to its corner, at full size.

The **Competitive** column lists that theme's own defaults. A blank cell means the same as the default theme (Cryptlight). Competitive
is for players who want less on screen: boxes and numbers stay, panels that repeat what a box or another panel already shows go, and
so do messages that are nice to know but change nothing. Sounds are the same in every theme.

`DefaultsTableTest` checks this table against the code: every feature, option and general setting has a row, and the second
column is its default (`on`/`off`, the number, or the name of the choice). If you change a default, change its row in the same
commit.

| Setting | Default | Why | Competitive |
|---|---|---|---|
| `run_overview` | on | The run's time, floor, phase, clear %, secrets, crypts and deaths: the panel every dungeon mod has. | |
| `run_overview.rooms_left` | on | While clearing, a row with the rooms on the map without a checkmark: what you'd otherwise count on the map. Shows nothing without the map in slot 9. | |
| `blood_mobs` | on | Hitting the Watcher's first mobs on time is the blood camper's job; every blood helper mod has this timer. | |
| `blood_mobs.row` | on | One row on Run overview ("Blood 0:24", then "Ready"), only from the door opening until the room is cleared; no panel of its own. | |
| `blood_mobs.alert` | on | A soft `info` title once, at the moment; the row alone is easy to miss while watching the mobs. | |
| `blood_mobs.only_mage` | on | The Mage usually camps blood; for the other four a title in the middle of the screen is noise. An unknown class counts as not Mage. | |
| `blood_mobs.sound` | on | The soft info sound. | |
| `blood_mobs.volume` | 70 | | |
| `run_splits` | on | Split times against your best are why players install a timer mod. | |
| `run_splits.end_table` | on | Up for 15 s after the score, when nothing else is; says where the run was lost. | |
| `run_splits.projected` | on | "≈6:36" on End takes no extra row. | |
| `run_splits.possible` | off | One more row moves a panel onto the chat at GUI scale 4 in colourblind mode. | |
| `run_splits.s_plus_row` | off | Same as `possible`: one more row, and the table may not outgrow the usual panel. | |
| `lobby_briefing` | on | Once per lobby, when nothing else is up: your best on the floor and where the last run there lost most. | |
| `score_estimate` | on | S or S+ is what most runs are played for. | |
| `score_estimate.alerts` | on | Once each per run, and good news. | |
| `score_estimate.speedWarning` | on | Quiet unless S+ is in reach; the one minute that saves the time points. | |
| `score_estimate.pointsLost` | on | Right after the run is when the party asks what went wrong; 15 s, in the panel's own room. | |
| `score_estimate.sound` | on | Alerts are rare enough to deserve a sound. | |
| `score_estimate.volume` | 70 | Under the game's own sounds. | |
| `teammates` | on | Who is dead and as which class: replaces reading the tab list. | |
| `teammates.death_count` | on | Fits beside the class; deaths cost score. | |
| `teammates.back_toast` | on | Rare, and says when to stop waiting. | off: says what the Party panel shows |
| `run_alerts` | on | Key, blood and Mimic titles are the classic dungeon alerts. | |
| `run_alerts.keyPickedUp` | on | Tells the team the door can be opened. | |
| `run_alerts.bloodOpened` | on | Starts the clock to blood cleared. | |
| `run_alerts.lastBloodMobs` | on | The party can start for the boss door while the last mobs die. | |
| `run_alerts.watcherDone` | on | The moment to go to the boss door. | |
| `run_alerts.mimicDead` | on | Only on floors 6 and 7, two score points. | |
| `run_alerts.sound` | on | | |
| `run_alerts.volume` | 70 | | |
| `three_weirdos` | on | A solver players otherwise get from another mod. | |
| `three_weirdos.chest_highlight` | on | The answer where it is used. | |
| `three_weirdos.mark_wrong` | off | Two more outlines with nothing to do; opinionated. | |
| `three_weirdos.alert` | on | Says which chest also to whoever isn't looking at the chests. | |
| `three_weirdos.sound` | on | | |
| `three_weirdos.volume` | 70 | | |
| `tic_tac_toe` | on | Solver. | |
| `tic_tac_toe.square_highlight` | on | The answer where it is used. | |
| `higher_or_lower` | on | Solver. | |
| `higher_or_lower.blaze_highlight` | on | The answer where it is used. | |
| `higher_or_lower.blaze_numbers` | on | The order at a glance while the blazes move. | |
| `creeper_beams` | on | Solver. | |
| `creeper_beams.pair_lines` | on | Pairs are found faster by a line than by a colour. | off: the colours and numbers say it |
| `creeper_beams.pair_numbers` | on | Colourblind safety; always on in colourblind mode. | |
| `starred_mobs` | on | Starred mob boxes are one of the most installed dungeon features. | |
| `starred_mobs.minibosses` | on | Minibosses drop the most; filled, so they stand out. | |
| `starred_mobs.fels` | on | Fels hide as blocks; the band tells them apart. | |
| `starred_mobs.panel` | on | How many are in sight, by kind, while the room is cleared. | off: the boxes say it |
| `starred_mobs.highlight_style` | lock_on | Brackets say "this one" at a glance without a heavy box. | box: the plain box, nothing that moves |
| `target_card` | on | The health of what you fight, beside the crosshair, without reading its tag. | |
| `target_card.teammates` | on | Class and level of the player you look at, as the tab list has them. | |
| `target_card.bosses` | on | The boss bar shows a share; the card gives the health in numbers. | |
| `terminal_helper` | on | Terminals are the F7 boss's hardest part to read. | |
| `terminal_helper.panes_ahead` | 3 | The next clicks without a wall of marks. | 1: only the pane to click |
| `terminal_helper.custom_gui` | on | Only the slots that matter, with the answer on them, is why players install a terminal GUI mod. | |
| `terminal_helper.block_wrong` | off | Opinionated: a click that does nothing can confuse; the player's choice. | |
| `terminal_helper.size` | 150 | Numbers read at a glance at GUI scale 2 and 4; a big board still shrinks to fit the screen. | |
| `terminal_helper.marks` | on | The answer on the tiles is the point of the board; off is for practising without help. | |
| `terminal_helper.hover` | on | Shows which tile a click will hit before it goes. | |
| `terminal_helper.click_sound` | on | A soft tick says the click went out; quiet, and only for clicks sent. | |
| `terminal_helper.animation` | theme | Moves where the theme moves (none in Competitive); Reduce motion stops it. | |
| `dragon_board` | on | In M7's last phase the five dragons, their health and which are done are what the fight is about. | |
| `real_livid` | on | Hitting a fake Livid wastes the burst; the outline marks the one to hit, read from the ceiling's wool. | |
| `real_livid.panel` | off | A sixth panel in the floor 5 boss with Second life up; the outline says it. | |
| `real_livid.highlight_style` | lock_on | As the starred mobs. | |
| `arrow_align` | on | Turning arrows by trial costs the device; a small number on each wrong one is all it takes, and nothing shows elsewhere. | |
| `maxor_crystals` | on | F7 and M7 only, and the laser waits for them. | |
| `maxor_crystals.not_placed_alert` | on | A forgotten crystal costs the phase. | |
| `maxor_crystals.laser_ready_alert` | on | The moment to hit Maxor. | |
| `maxor_crystals.sound` | on | | |
| `maxor_crystals.volume` | 70 | | |
| `ultimate_moment` | on | The Wish or Castle of Stone used at the line it was saved for; one soft title at a boss line that comes once a run, never a guess (no class known, no title). | |
| `ultimate_moment.livid` | on | Healer and Tank: Livid's first line, the moment NoammAddons' list has for them. | |
| `ultimate_moment.sadan` | on | Every class: the giants are when the whole party uses its ultimate. | |
| `ultimate_moment.maxor` | on | Healer only: the enraged line comes as chat and as a subtitle, shown once. | |
| `ultimate_moment.goldor` | on | Healer and Tank: Goldor's fight after the terminals. | |
| `ultimate_moment.sound` | on | The soft info sound. | |
| `ultimate_moment.volume` | 70 | | |
| `room_secrets` | on | Secrets are a fifth of the score, and the action bar's count is easy to miss. | |
| `before_boss` | on | Said once, in the alert that comes anyway. | |
| `before_boss.puzzles` | on | Part of what S+ still takes. | |
| `before_boss.failed` | on | A failed puzzle's points come back with an Architect's First Draft; said while there is still time to use one. | |
| `before_boss.secrets` | on | Part of what S+ still takes. | |
| `before_boss.crypts` | on | Part of what S+ still takes. | |
| `puzzle_status` | off | A sixth run panel has no room at GUI scale 4; the tab list and Before-boss say it. | |
| `puzzle_fails` | on | Other dungeon mods tell a failed puzzle at once; a toast while the First Draft can still win the points back. | |
| `puzzle_fails.fail` | on | Which puzzle failed, which the game's own line doesn't say. | |
| `puzzle_fails.open_again` | on | Only the one who used the First Draft sees a line about it; the party learns it here. | |
| `puzzle_fails.done` | off | Nice to know, changes nothing: the tab list says it too. | |
| `open_terminals` | on | A word over each open terminal in sight, gone when it is done: the party spreads out instead of queueing at one. | |
| `open_terminals.alone` | off | A teammate standing there may just be passing; the label stays until the terminal is really done. | |
| `second_life` | on | Mask and Phoenix timers are what the boss fight's deaths are about. | |
| `second_life.while_clearing` | off | A sixth panel while clearing; the alert and message still come. | |
| `second_life.used_alert` | on | You were saved and have no second life now. | |
| `second_life.ready_toast` | on | Says when to play safe no more. | |
| `second_life.boss_waits` | on | The boss can't be hurt or hasn't started yet: nothing to waste a burst on. | |
| `second_life.livid_alert` | on | The moment Livid can be hit, so it isn't missed while watching for the real one. | |
| `second_life.sound` | on | | |
| `second_life.volume` | 70 | | |
| `terminal_progress` | on | Goldor's sections are where F7 runs are lost. | |
| `terminal_progress.names` | on | Who is on which task without asking. | off: the count is enough |
| `terminal_progress.gate_blocks` | on | Without it the panel can hang on "Gate: Opening" when the game says no more; one block read per tick, only while a gate may stand. | |
| `terminal_progress.gate_outline` | on | After the last task the gate is where the party runs next; one thin `warning` outline, only while its block says it stands, gone when it falls. | |
| `party_lineup` | on | Lobby and party finder only, when nothing else is up. | |
| `kit_check` | on | Running out of leaps or TNT in a run is a classic mistake; lobby only. | |
| `kit_check.min_leaps` | 4 | Enough for the leaps of one F7 boss fight. | |
| `kit_check.min_superboom` | 8 | Crypts and walls for one clear. | |
| `kit_check.start_message` | on | Last chance before Mort's door closes. | |
| `class_tags` | on | One letter over each teammate in the boss: hides nothing the name didn't. | |
| `class_tags.show` | boss_only | While clearing everyone is spread out and the tags are clutter. | |
| `class_tags.full_name` | off | The letter is enough and narrower. | |
| `leap_classes` | on | Finding the healer by letter beats reading five names mid-fight; marks only, the menu works as before. | |
| `wanted_items` | on | Marks nothing until you type `/dk want <item>`, so on costs nothing; then it is why you typed it. | |
| `wanted_items.sound` | on | Once per chest, and only when it holds something you asked for. | |
| `wanted_items.volume` | 70 | | |
| `low_health` | on | Says it once, again only after a heal to 60% (no ringing in a long fight). | |
| `low_health.threshold` | 30 | Low enough not to ring for chip damage. | |
| `low_health.sound` | on | The one critical sound. | |
| `low_health.volume` | 70 | | |
| `click_gui` | on | The menu players know from other SkyBlock mods; off opens the classic screen. | |
| `click_gui.blur` | on | Panels read better over a soft world; Competitive never blurs. | |
| `click_gui.animations` | on | Part of the look; Reduce motion and Competitive stop it anyway. | |
| `click_gui.glow` | on | Says which panel the mouse is on. | |
| `click_gui.sounds` | on | A quiet click that a switch took. | |
| `click_gui.remember` | on | A layout you made should still be there next time. | |
| `screens` | on | The game's own screens drawn in the theme; off leaves them as they come. | |
| `screens.title` | on | The first screen a player sees should look like the mod. | |
| `screens.buttons` | on | A themed screen with the game's grey buttons would look unfinished. | |
| `screens.backdrop` | on | The theme's scene in place of the panorama; Competitive keeps the panorama anyway. | |
| `screens.animatedBackdrop` | on | A few embers or a slow drift; Reduce motion holds them. | |
| `screens.wordmark` | on | Says which mod draws the screen. | off: quiet |
| `screens.pause` | on | Esc is the screen a player opens most; it should look like the title screen. | |
| `screens.dkRow` | on | The settings and the HUD editor one click from Esc, without typing `/dk`. | |
| `screens.containers` | on | Chests and every Hypixel menu are most of the screens a player opens; slots stay where they are. | |
| `screens.hideFiller` | on | A menu's real buttons read at a glance without the wall of blank panes; they still click. | |
| `screens.tooltips` | on | A grey-purple game tooltip on a themed menu would be the one thing left out; the text keeps Hypixel's colours. | |
| `debug_logging` | off | For bug reports only; fills the game log. | |
| `theme` | cryptlight | The showcase. | |
| `panelBackground` | on | Without it text over snow is hard to read. | |
| `reduceMotion` | off | Motion is part of Cryptlight; Competitive has none anyway. | |
| `colourblind` | off | The player's choice; glyphs take width. | |
| `hudScale` | 100 | Sharp at every GUI scale. | |
| `hideSidebar` | if_covered | Two texts over each other help nobody; it comes back where nothing covers it. | |
| `makeWay` | on | Whoever holds Tab or opens F3 wants to read that, and at GUI scale 4 our column lies on both; the panels fade to 25% (120 ms) under the player list and aren't drawn under F3. Alerts and toasts stay. | |

**Switching theme** changes none of these. When the theme changes (the picker in General, or `/dk set theme`) and the new theme has defaults that differ from what is set,
one chat line offers them: "[DK] Competitive has its own defaults for 5 settings · use them", the count's tooltip naming each change. "use them" types
`/dk theme defaults`, which takes them and names each in its answer; `/dk theme defaults` works at any time for the theme that is on. A setting is taken only while
it holds what some theme gives it by default: a value no theme has as its default (Terminal helper marking 2 panes) is the player's own and stays. A fresh install
is Cryptlight with the registered defaults, so it needs nothing taken. Both themes share the default layout: Competitive's panels are
narrower and so already sit tighter; moved panels are never part of the offer.
