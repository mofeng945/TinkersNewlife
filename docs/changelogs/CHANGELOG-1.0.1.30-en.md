# Tinker's Newlife 1.0.1.30

## Dragon taming and exploration

- Ancient fragments in the appropriate Bastion Remnant, End City, and Nether Fortress chests unlock assembly of the Flying Sword, Tang Sabre, and Long and Short Blades. Workstation layouts and outputs check each player's unlocks. Flying Sword repairs remain available. The fragments are also available in Creative mode.
- With Ice and Fire installed, forge the dragon-taming fragment from a manuscript using reusable smithing catalysts. Hold it in first person to read it like a map. The two-handed pose unfolds the page with a page-turn sound and progressively reveals the illustration and localized English or Chinese text. Studying it demonstrates assembly with a dragonbone core, wooden shaft, and iron wraps, then unlocks Dragon Staff crafting and points you to the Tinker's Anvil. Learned players can replay the demonstration for free.
- Updated the taming ritual's circles and effects. Taming becomes more likely as the dragon loses health and is guaranteed at or below 20% health. Stored dragons contribute to the staff's displayed attack stat.
- Browse, release, and recall dragons through the roster, which shows their models, armor, growth, health, attributes, and status. Added help, animated stars, sigils, preview fitting across multiple body parts, and a revival progress ring. Stored healing updates in the roster, and release and recall preserve health ratios.
- The 3D Dragon Staff displays Tinkers' Construct materials per part. Updated its grip, swing, summon, and deployment animations, with soul indicators, elemental glows, and trails.
- Added eleven staff abilities and individual icons. The abilities cover inherited defenses, roster-scaled stats, the Dragon King Pit, revival on death, growth, stored healing, frenzy stacks, obstacle phasing, mounted biting, tactical deployment, and dragon spellcasting. The pit tracks permanent growth separately from its temporary release bonus. Mounted biting uses Ice and Fire's native prey animation.
- The full-window tactical view supports zoom, a scale indicator, entity labels, a floating command menu, and a deployment list. Deploy or recall dragons and issue move, attack, breath, follow, and cancel orders. Dropped items, experience orbs, and dragon parts are filtered out of the markers. With Iron's Spells 'n Spellbooks installed, deployed dragons can cast supported spells automatically or through tactical orders.
- Added the dragon-taming advancement chain and milestones for recording dragons, filling a staff, pit contests, tactics, magic, biting, revival, nest buffs, and high dragon attributes. Updated icons and enabled chat announcements for visible Tinker's Newlife advancements.
- Tamed Ice and Fire dragons are immune to damage attributed to their owner, including the owner's sword beams and projectiles. Standardized the Chinese name for lightning dragons.

## Materials and combat

- Added Stellar Steel and Flowing Starlight through the Enigmatic Legacy integration, with Star Rift, Dimensional Hunt, and Star Aegis. Ranged Crystallized Dragonbone parts gain Crystalshot and retain their catalyst trait.
- Added Etherium through the Enigmatic Legacy integration, with Ethereal, Blood Spirit, and Void Shelter. Added generated material textures and a pulsing full-bright effect for wizard armor, adjusted wizard armor slots, and fixed Void Shelter's production mappings and reduction of Soul Strike damage. Liquid Evil processing and fuel can work with Enigmatic Legacy alone. Corrected integration conditions for some Iron's Spells material recipes.
- Dreadsteel strong attacks launch a single luminous crescent at a randomized roll, including when swinging into empty space. The arc uses swept collision, travels up to 32 blocks, leaves a fading starry trail, and plays the trident throw sound. Thrown Ghost Ingot melee tool echoes spin around their flight axis.
- Updated spear attacks to thrust quickly and retract gradually, with dedicated right-handed first-person rendering. Adjusted third-person aim, raising interpolation, and charge speed thresholds. Synchronized accepted attacks and block-breaking animations, and kept the grip steady when durability changes.
- Fixed multiplayer whip input and retraction behavior. Fixed Flying Sword main-hand attack damage and speed when Curios data overrides its attributes.

## World generation, compatibility, and performance

- Sleepwake Churches have more candidate positions in the Overworld and White Space. Improved terrain selection, foundations, slope cutting, shallow-water fill, and entrance alignment.
- Patchouli integration loads when Patchouli is present. Fixed dedicated-server startup paths that loaded client classes. Tinker's Newlife ships as one main mod JAR.
- Reduced world scans, equipment polling, and client allocations across Apostle indexing, Cognitive Mask, Construct, armor tracking, and UI caching. Fixed repeated Tinkers' Construct `ToolStack` warnings when Spiritual Ether checked ordinary items.
- NL Optimizer 0.4.6 is available as a separate optional mod. It adds startup and join diagnostics, loading-screen redraws, resource and debug-log optimizations, JEI search and NBT memory improvements, Oculus staging-buffer cleanup, ambient particle limits, bounded chunk pregeneration, and dedicated-server diagnostics with optional adaptive simulation distance. [NL Optimizer maintenance notes](<../../optimization/维护备忘录.md>)
