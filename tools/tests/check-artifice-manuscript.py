"""Check the manuscript's recipe and spell roster without launching Forge."""

import json
import re
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
MAIN = ROOT / "src/main"
MOD = MAIN / "java/com/mofengbaizhi/tinkersnewlife"
SPELLS = MOD / "integration/irons_spellbooks"


class ArtificeManuscriptCheck(unittest.TestCase):
    def test_casting_recipe(self):
        path = MAIN / "resources/data/tinkersnewlife/recipes/casting/artifice_manuscript.json"
        recipe = json.loads(path.read_text(encoding="utf-8"))
        self.assertEqual(recipe["type"], "tconstruct:casting_table")
        self.assertEqual(recipe["cast"], {"item": "tconstruct:silky_cloth"})
        self.assertIs(recipe["cast_consumed"], True)
        self.assertEqual(recipe["fluid"], {"fluid": "tconstruct:molten_manyullyn", "amount": 90})
        self.assertEqual(recipe["cooling_time"], 60)
        self.assertEqual(recipe["result"], "tinkersnewlife:artifice_manuscript")
        self.assertIn({"type": "forge:mod_loaded", "modid": "irons_spellbooks"}, recipe["conditions"])

    def test_spell_roster(self):
        registration = (SPELLS / "ArtificeSchool.java").read_text(encoding="utf-8")
        entries = re.findall(r'SPELLS\.register\("([^"]+)", (\w+)::new\)', registration)
        parents = {}
        for spell_id, java_class in entries:
            source = (SPELLS / f"{java_class}.java").read_text(encoding="utf-8")
            declaration = re.search(rf"\bclass {java_class} extends (\w+)", source)
            self.assertIsNotNone(declaration, java_class)
            parents[spell_id] = declaration.group(1)
        self.assertEqual(
            {spell_id for spell_id, parent in parents.items() if parent == "LearnableArtificeSpell"},
            {"melting_hell", "slime_contraption", "slime_trap", "tinkering_strike", "clay_double", "artifice_ward", "magma_cluster", "slime_cannon"},
        )
        self.assertEqual(parents["living_furnace"], "AbstractSpell")
        self.assertEqual(parents["portable_tank"], "AbstractSpell")


if __name__ == "__main__":
    unittest.main()
