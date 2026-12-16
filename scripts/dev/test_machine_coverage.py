# SPDX-License-Identifier: MIT
from collections import Counter
from pathlib import Path
import re
import unittest


class MachineCoverageTest(unittest.TestCase):
    def test_inventory_has_one_decision_per_definition_and_method(self):
        docs = Path(__file__).resolve().parents[2] / "docs"
        report = (docs / "core-port-machines.md").read_text(encoding="utf8")
        review = (docs / "machine-coverage.md").read_text(encoding="utf8")
        definitions, calls = report.split("## ")[1:3]
        sections = dict(section.split("\n", 1) for section in review.split("## ")[1:])
        machines = sections["Machine decisions"]
        methods = sections["Builder calls"]
        names = re.findall(r"`([A-Z0-9_]+)`", definitions)
        skipped = re.findall(r": \.([a-zA-Z]+)\(", calls)
        self.assertEqual(len(names), int(re.search(r"Machines \((\d+)\)", definitions)[1]))
        self.assertEqual(len(skipped), int(re.search(r"Builder calls \((\d+)\)", calls)[1]))
        self.assertEqual(Counter(names), Counter(re.findall(r"`([A-Z0-9_]+)`", machines)))
        self.assertEqual(Counter(set(skipped)), Counter(re.findall(r"`([a-zA-Z]+)`", methods)))
