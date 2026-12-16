# SPDX-License-Identifier: MIT
import unittest
from diagnose import analyze

class DiagnoseTests(unittest.TestCase):
    def test_known_pack_warnings_are_separate_and_pass(self):
        warning = "[main/ERROR] Invalid REFMAP JSON in : Expected BEGIN_OBJECT but was STRING\n"
        r = analyze(warning * 2 + "INFO All 53 required tests passed :)")
        self.assertEqual(r["status"], "passed")
        self.assertEqual((len(r["known"]), r["known"][0]["count"], r["tests"]["passed"]), (1, 2, 53))
        self.assertEqual(analyze("GTOCEuM Core names a missing block farmersdelight:rich_soil")['status'], 'failed')

    def test_recipe_lookup_and_capacity_failures(self):
        for problem in ("failed to add recipe from staging into lookup DB: gtceu:extractor/example",
                        "Recipe gtoceum_core:example is trying to add more inputs than its recipe type can support"):
            self.assertEqual(analyze(problem + "\nBUILD SUCCESSFUL")['status'], 'failed')

    def test_modern_lookup_rejections_survive_successful_reload(self):
        log = ("Attempted to add GTRecipe: gtceu:mixer/a, without exact duplicate/conflict\n"
               "Attempted to add GTRecipe: gtceu:mixer/b, which conflicts with gtoceum_core:mixer/c\n")
        result = analyze(log * 2 + "BUILD SUCCESSFUL")
        self.assertEqual(result['status'], 'failed')
        self.assertEqual(result['conflicts'], ['gtceu:mixer/a', 'gtceu:mixer/b'])

    def test_missing_steam_machine_ingredients_are_regressions(self):
        warning = "Couldn't parse data file 'gtoceum_core:shaped/steam_bath': Missing tag: 'c:screws/rubber'\n"
        self.assertEqual(analyze(warning)['status'], 'failed')

    def test_empty_and_reloads(self):
        self.assertEqual(analyze('')['status'], 'incomplete')
        self.assertEqual(analyze("Added 11 recipes ported from GTOCore\n" * 2)['recipe_ids'], [11, 11])

    def test_new_english_and_chinese_failures(self):
        r = analyze("src/A.java: error: cannot find symbol\n编译失败: 找不到符号\nTests 2 failed")
        self.assertEqual(r["status"], "failed")
        self.assertEqual(len(r["problems"]), 3)
        self.assertEqual(r["tests"]["failed"], 2)
    def test_nonzero_exit_code_preserved(self):
        self.assertEqual(analyze("BUILD SUCCESSFUL", 7)["exit_code"], 7)

if __name__ == "__main__": unittest.main()
