# Tinkers Newlife 1.0.1.32

December 29, 2026 · Minecraft 1.20.1 · Forge · Changes since 1.0.1.31-hotfix3

## Tinker's Spellbook

With Iron's Spells 'n Spellbooks installed, assemble a modular spellbook at a Tinker's Anvil. Try a leather cover, paper pages, a wooden spine and a flint inscription. Equip it in the spellbook slot to activate its bonuses.

| Part | Units | Material options | Stats |
| --- | ---: | ---: | --- |
| Cover | 3 | 28 | Base spell power and capacity multiplier |
| Pages | 4 | 13 | Base capacity and cast time reduction |
| Spine | 2 | 62 | Spell power multiplier and cooldown reduction |
| Inscription | 1 | 45 | Cast time reduction and base spell power |

- Each book costs 10 material units. The pack defines 117 distinct materials, some suitable for multiple parts. Installed integrations and data packs determine availability. Gold is used for inscriptions and paper for pages. Amethyst and quartz inscriptions have dedicated Part Builder recipes.
- Materials can trade power for capacity or extend casting time and cooldowns. Spell slots equal `7 + floor((page capacity + Archive level + 2 × Appendix level) × cover multiplier)`. Bundled combinations yield 9–39 slots before upgrades and up to 50 with Appendix III.
- The cover and pages determine the name prefix. Hold Shift for stats or Ctrl for parts. Find finished books and the starter build in the tools tab, with parts and casts in the parts tab.
- Added four hand-drawn parts, twelve gold, sand and red sand casts, and dark station outlines. The layered inventory icon, held and dropped models, hip placement and open pages have distinct views. Material textures use the Tinkers' generator. Updated material variants, animation metadata and both guide languages.

### Upgrades and traits

Books start with three upgrade slots and one ability slot. Each upgrade costs one upgrade slot per level, up to level III.

| Upgrade | Per level | Material trait | Per matching part |
| --- | --- | --- | --- |
| Appendix | +2 base capacity | Archive | +1 base capacity |
| Focusing Seal | +8% base spell power | Ink Resonance | +2.5% base spell power |
| Loop Binding | +5% cooldown reduction | Rhythm | +1.5% cooldown reduction |
| Shorthand | +5% cast time reduction | Fluency | +1.5% cast time reduction |

## Specialization and upgrade orbs

- Spell Power Specialization grants 5% power for one school per application on modular staffs and the spellbook. Combine hogskin, paper, a Book and Quill and the school's focus for one upgrade slot. Repeat a school or mix schools. One unnumbered modifier tracks each school separately and uses native percentage formatting.
- Recipe reloads discover registered schools with usable power attributes and focus items, including add-ons. Data packs can override generated recipes by ID. If focuses overlap, the station selects one matching recipe.
- Apply Iron's upgrade orbs to compatible modifiable equipment at a Tinker Station or Tinker's Anvil. Put equipment in the tool slot and one stack of orbs in the inputs. Each operation uses one orb and respects Iron's slot and upgrade limits. Orb bonuses stack with specialization.

## Selecting and inscribing spells

- The HUD frames the current spell and shows up to three smaller neighbors above and below. Selection wraps and slides in either direction. Drag the HUD in the F6 editor and press Esc to save.
- In first person, use the spell wheel control to raise the book and scroll to turn pages. The main-hand item is hidden temporarily and the HUD stays behind the book. The left page shows the icon, name, school, level, mana cost, cast time and cooldown. The right page shows the description and dynamic effects. Cooldowns account for the casting source. Unlearned spells use Iron's obfuscation rules. Fixed formatting errors in descriptions containing percent signs.
- In third person the HUD stays on screen while the local character opens the equipped book and turns pages. The held item and hip book are temporarily hidden. Supports standard Iron's open models and the spellbook's material appearance. This animation is local to the client.
- Scroll five slots at a time at the inscription table when a book exceeds 15 slots. Buttons target the actual slot index, supporting the first 128 slots within the existing packet format.

## Dragon Staff transfers

- Pass the staff to another player. Stored dragons take the releasing player's ownership on normal release or tactical deployment. Failed ownership changes keep the stored record. Releases no longer count as new taming achievements.
- Dragons already in the world keep their owner. The staff checks loaded dragons across dimensions and frees a slot when another owner is confirmed. Unloaded or unconfirmed dragons remain listed. Recall, renaming and orders still check the live dragon's owner.
- Old staff ownership fields and stored owner IDs are cleared. Duplicate registration protection remains in place, and herd bonuses use the current holder when refreshing.

## Creative inventory, compatibility and existing saves

- Tools and parts use native Tinkers' variant enumeration for all visible, compatible registered materials, including add-ons. Duplicate tool stacks are filtered and glove ring slots are initialized. Venom is excluded from new inscriptions and repair kits.
- Fixed a startup crash from resolving `SpellDamageSource` during slime contraption projectile registration without Iron's Spells. Optional bucket models fall back to empty containers when both the fluid and bucket are absent.
- The spellbook uses `tinkersnewlife:tinkers_spellbook`. Older item and modifier IDs migrate, and retired materials retain legacy stats on existing books. Missing materials, missing spells and insufficient capacity trigger safeguards for stored spells. Older school-specific upgrades merge while retaining bonuses and spent slots.
- Bundles Starall Lib 1.4.4 and MixinExtras Forge 0.5.4. Replace the older Tinkers Newlife JAR when updating. Spellbook and dragon features require Iron's Spells 'n Spellbooks and Ice and Fire respectively.
