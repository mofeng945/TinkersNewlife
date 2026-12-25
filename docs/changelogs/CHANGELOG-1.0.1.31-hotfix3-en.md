# Tinkers Newlife 1.0.1.31-hotfix3

- **Optional Iron's Spells integration.** Moved the Magma Cluster Bomb entity registration into the Iron's Spells integration registry, which is loaded only when that mod is present. Without Iron's Spells, the common entity registration path no longer resolves types such as `SpellDamageSource`, fixing the startup crash.
