# SPDX-License-Identifier: MIT
import unittest

from audit.activities import OW, flights, mines, storage
from audit.graph import CORE, GT, MC, resolve

MINERAL = 'gregtech_mineralogy:'
RING = 'stellaris_far_orbits:saturn_ring'
SOLAR = 'stellaris_far_orbits:solar_surface'
IRON = MC + 'iron_pickaxe'
DIAMOND = MC + 'diamond_pickaxe'
SILK = 'source/silk_touch'


class SpecialOreTest(unittest.TestCase):
    def setUp(self):
        drives = {'1': dict(fuel='fuel1'), '6': dict(fuel='fuel6'), '7': dict(fuel='fuel7')}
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
        ancient = {MINERAL + 'actinolite_ore': dict(tool=IRON, drop=MINERAL + 'raw_actinolite'),
                   MINERAL + 'sardonyx_ore': dict(tool=IRON, drop=MINERAL + 'raw_sardonyx'),
                   GT + 'certus_quartz_ore': dict(tool=IRON, drop=GT + 'raw_certus_quartz')}
        ring = MINERAL + 'raw_schreibersite'
        storage(self.graph, self.source)
        flights(self.graph, dict(bodies={RING: 6}), self.source)
        mines(dict(ores={}, fluids={}, specialOres={
            CORE + 'ancient_world': ancient,
            RING: {MINERAL + 'schreibersite_ore': dict(tool=IRON, drop=ring)}}), self.source)
        structure = [IRON, MC + 'diamond_block', GT + 'steel_block']
        drops = {ore['drop'] for ore in ancient.values()}
        self.assertTrue(drops.isdisjoint(self.known(*structure)))
        self.assertTrue(drops.issubset(self.known(*structure, CORE + 'ancient_reactor_core')))
        launch = {group[0] for group in self.graph['sources']['fly/' + RING]['inputs']}
        self.assertIn(ring, self.known(*launch, IRON))
        for gate in (CORE + 'saturn_ring_data_chip', CORE + 'rocket_drive_6', CORE + 'debris_deflector',
                     GT + 'equipment_foundry', 'fuel6'):
            with self.subTest(gate=gate):
                self.assertNotIn(ring, self.known(*(launch - {gate}), IRON))

    def test_older_exports_do_not_invent_collectibles(self):
        mines(dict(ores={}, fluids={}), self.source)
        self.assertEqual(self.graph['sources'], {})

    def test_solar_band_and_fringe_share_the_surface_gate_but_keep_their_own_drops(self):
        band = CORE + 'tartarite_ore'
        fringe = MINERAL + 'periclase_ore'
        data = dict(bodies={SOLAR: 7}, ores={}, fluids={}, specialOres={SOLAR: {
            band: dict(tool=DIAMOND, drop=CORE + 'raw_tartarite'),
            fringe: dict(tool=IRON, drop=MINERAL + 'raw_periclase')}})
        flights(self.graph, data, self.source)
        mines(data, self.source)
        self.assertNotIn('solar_ore', self.graph['sources'])
        launch = {group[0] for group in self.graph['sources']['fly/' + SOLAR]['inputs']}
        self.assertNotIn(band, self.known(SILK, 'visit/' + SOLAR + '_orbit'))
        self.assertNotIn(fringe, self.known(*launch, IRON))
        self.assertIn(MINERAL + 'raw_periclase', self.known(*launch, IRON))
        self.assertIn(CORE + 'raw_tartarite', self.known(*launch, DIAMOND))
        self.assertTrue({band, fringe}.issubset(self.known(*launch, SILK)))
        for gate in (CORE + 'thermal_radiation_shield', CORE + 'rocket_drive_7', 'fuel7'):
            with self.subTest(gate=gate):
                self.assertNotIn(band, self.known(*(launch - {gate}), SILK))

    def test_detached_solar_feature_does_not_gain_a_synthetic_silk_route(self):
        flights(self.graph, dict(bodies={SOLAR: 7}, specialOres={}), self.source)
        self.assertNotIn(CORE + 'tartarite_ore', self.known('visit/' + SOLAR, SILK))

    def test_legacy_solar_feature_preserves_only_the_silk_route(self):
        flights(self.graph, dict(bodies={SOLAR: 7}), self.source)
        self.assertIn(CORE + 'tartarite_ore', self.known('visit/' + SOLAR, SILK))
        self.assertNotIn(CORE + 'raw_tartarite', self.known('visit/' + SOLAR, DIAMOND))
