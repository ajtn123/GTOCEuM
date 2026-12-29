# SPDX-License-Identifier: MIT
import unittest

from audit.activities import OW, flights, mines, storage
from audit.graph import CORE, GT, MC, resolve

MINERAL = 'gregtech_mineralogy:'
RING = 'stellaris_far_orbits:saturn_ring'
IRON = MC + 'iron_pickaxe'
DIAMOND = MC + 'diamond_pickaxe'
SILK = 'source/silk_touch'


class SpecialOreTest(unittest.TestCase):
    def setUp(self):
        drives = {'1': dict(fuel='fuel1'), '6': dict(fuel='fuel6')}
        self.graph = dict(environment=[OW], recipes=[], requirements={}, research={}, sources={}, tools={},
                          quantities={}, craftingYields={}, items=set(), drives=drives)

    def source(self, name, outputs, *inputs):
        self.assertNotIn(name, self.graph['sources'])
        groups = [[key] if isinstance(key, str) else key for key in inputs]
        self.graph['sources'][name] = dict(inputs=groups, outputs=set(outputs))

    def known(self, *seeds):
        return resolve(self.graph, 8, seeds, external=False)[0]

    def test_pockets_preserve_host_and_tool_alongside_regular_veins(self):
        block = MINERAL + 'deepslate_taaffeite_ore'
        drop = MINERAL + 'raw_taaffeite'
        nether = MINERAL + 'netherrack_red_beryl_ore'
        data = dict(ores={MC + 'overworld': {'regular': ['ordinary_drop']}}, fluids={}, specialOres={
            MC + 'overworld': {block: dict(tool=DIAMOND, drop=drop)},
            MC + 'the_nether': {nether: dict(tool=IRON, drop=MINERAL + 'raw_red_beryl')}})
        mines(data, self.source)
        self.assertIn('ordinary_drop', self.known(IRON))
        self.assertNotIn(drop, self.known(IRON))
        self.assertIn(drop, self.known(DIAMOND))
        self.assertNotIn(block, self.known(DIAMOND))
        silk = self.known(SILK)
        self.assertIn(block, silk)
        self.assertNotIn(nether, silk)
        self.assertIn(nether, self.known(SILK, 'visit/minecraft:the_nether'))
        self.assertNotIn(MINERAL + 'taaffeite_ore', silk)
        self.assertNotIn(MINERAL + 'purified_taaffeite_ore', self.known(SILK, DIAMOND))

    def test_fringe_finds_require_the_reactor_or_equipped_flight(self):
        ancient = MINERAL + 'raw_sardonyx'
        ring = MINERAL + 'raw_schreibersite'
        storage(self.graph, self.source)
        flights(self.graph, dict(bodies={RING: 6}), self.source)
        mines(dict(ores={}, fluids={}, specialOres={
            CORE + 'ancient_world': {MINERAL + 'sardonyx_ore': dict(tool=IRON, drop=ancient)},
            RING: {MINERAL + 'schreibersite_ore': dict(tool=IRON, drop=ring)}}), self.source)
        structure = [IRON, MC + 'diamond_block', GT + 'steel_block']
        self.assertNotIn(ancient, self.known(*structure))
        self.assertIn(ancient, self.known(*structure, CORE + 'ancient_reactor_core'))
        launch = {group[0] for group in self.graph['sources']['fly/' + RING]['inputs']}
        self.assertIn(ring, self.known(*launch, IRON))
        for gate in (CORE + 'saturn_ring_data_chip', CORE + 'rocket_drive_6', CORE + 'debris_deflector',
                     GT + 'equipment_foundry', 'fuel6'):
            with self.subTest(gate=gate):
                self.assertNotIn(ring, self.known(*(launch - {gate}), IRON))

    def test_older_exports_do_not_invent_collectibles(self):
        mines(dict(ores={}, fluids={}), self.source)
        self.assertEqual(self.graph['sources'], {})
