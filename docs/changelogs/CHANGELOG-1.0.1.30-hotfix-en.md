# Tinker's Newlife 1.0.1.30-hotfix

## Fixes

- **Lootr compatibility:** AE2 rate scans and Construct sweeps skip containers with pending loot tables so they do not generate loot before Lootr can convert the chest. Eligible personal chests grant manuals on open; previously opened Lootr chests can grant missed manuals if they still retain the original loot table. Each manual remains limited to one claim per player.
- **Dragon Staff transfers:** A successful recall updates the persistent staff binding and removes stale entries from carried staves. Other staves reconcile when retrieved. A failed recall or a full staff leaves ownership unchanged.
- **Dreadsteel slash:** Damage follows the same swept crescent geometry used for rendering. The wake does not deal damage. Normal and Dovahkiin true damage both respect tamed dragons' protection from their owner.
- **Momo music:** Living bosses update nearby players' combat music state, and the client actively starts the encounter track. It still respects the Music volume slider.
- Fixed missing material textures on generated Flying Sword models and corrected some modifier ingredient quantities and matching. Swords in the old feet Curios slot can migrate when the new slot is empty.

## Updates

- **Flying Sword and cultivation manuscript:** The cyan paper fragments use the original sword silhouette and feature interactive assembly and partially blurred ink. The sword has a dedicated Curios slot, compact 16-pixel displays, and a rotating tooltip model. Riding has a mounting sequence, a sideways clasped-hands pose, steady held items and trails. Qi Control adds hold-to-guide flight and flowing edge lights.
- **Sword Follow Heart:** Five ranks now grant one additional strike and translucent phantom per rank. Only the original sword hovers at rest. On attack, phantoms spread into a fan, remain upright until their turn, and launch sequentially over the player. **Sword Sentience** replaces the manual chase toggle and pursues hostile or player-marked targets automatically, with intermittent blue-white lightning around the blade.
- **Dragon Staff:** Studying the manuscript now assembles the parts by hand. At rank three, right-click a dragon card to rename it without a name tag. All ranks get a rotating tooltip model and colored inventory dots for stored dragons. Rank five adds runes, flowing skull edges, soul-to-eye pulses, an inventory hexagram and an overhead soul display. The staff retains soul effects when held, dropped, or displayed in a frame.
- **Rituals and impact effects:** Dragon Staff circles fit the dragon's body and parts. Rank five adds light traveling between the staff and the circle, and a translucent spectral skull that rises and bites in red, blue, or violet. The starfields under both dragon transitions and Momo's death ward now fill their outer circles.
- **Dreadsteel visuals:** Updated the purple crescent, its smooth fading curtain, and two long edge trails. Violet snowflakes drift away and fade along the flight path.
- The separate **NL Optimizer 0.4.7** adds missing resource metadata to fix Forge's ResourcePackInfo warning. The repository also includes a workspace art production skill.
