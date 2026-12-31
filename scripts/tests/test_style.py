# SPDX-License-Identifier: MIT
import json
import re
import unittest

from port import style

ENGLISH, CHINESE = 'en_us', 'zh_cn'


class Style(unittest.TestCase):
    def check(self, language, key, *texts):
        for text, expected in texts:
            with self.subTest(text, key=key):
                styled = style.styled(language, key, text)
                self.assertEqual(styled, expected)
                self.assertEqual(style.styled(language, key, styled), expected, 'The next run changes it again')

    def test_numbers_and_units(self):
        self.check(ENGLISH, 'a',
                   ('999 of 1024mB', '999 of 1,024 mB'), ('12345.6789 EU/t', '12,345.6789 EU/t'), ('0.12345', '0.12345'),
                   ('§71000EU', '§71,000 EU'), ('9223372036854775807', '9,223,372,036,854,775,807'),
                   ('MK1000 #1234', 'MK1000 #1234'), ('DD-1672', 'DD-1672'), ('%sEU at §f1800K§r', '%s EU at §f1,800 K§r'),
                   ('144L', '144 mB'), ('1-10 and 5 ~ 20 K', '1–10 and 5–20 K'), ('Y -56-30', 'Y -56 to 30'))
        self.check(CHINESE, 'a', ('Y -56-30', 'Y -56 至 30'), ('每20 ticks', '每 20 刻'))
        self.check(ENGLISH, 'gtceu.machine.hv_mixer.tooltip', ('Mix-O-Matic 9001', 'Mix-O-Matic 9001'))
        self.check(ENGLISH, 'block.gtoceum_core.game_2048', ('2048 Game', '2048 Game'))
        self.assertEqual(style.styled(CHINESE, 'quests.x.1.quest_desc', ['1500000 点。', '1024 个。']), ['1,500,000 点。', '1,024 个。'])

    def test_compounds_have_hyphens(self):
        for text, expected in (
                ('High Pressure Steam Miner', 'High-Pressure Steam Miner'), ('Ultra High Power IC', 'Ultra-High-Power IC'),
                ('Lightly Hydro Cracked Gas', 'Lightly Hydro-Cracked Gas'), ('%s Coated %s Rotor', '%s-Coated %s Rotor'),
                ('Hyper Stable Self Healing Adhesive', 'Hyper-Stable Self-Healing Adhesive'), ('Nano Scale Power IC', 'Nanoscale Power IC'),
                ('Electronic Grade Silicon', 'Electronic-Grade Silicon'), ('Ultra Fine Grinding', 'Ultra-Fine Grinding'),
                ('Low Power', 'Low Power'), ('High Voltage Coil', 'High Voltage Coil'), ('Non Fluid', 'Non-Fluid'),
                ('Ultra Low Voltage', 'Ultra Low Voltage'),
                ('Aluminium Reinforced with Silicon Carbide', 'Aluminium Reinforced with Silicon Carbide')):
            self.check(ENGLISH, 'material.a.b', (text, expected))

    def test_names_have_the_colors_of_their_tiers(self):
        for language, key, text, expected in (
                (ENGLISH, 'block.gtoceum_core.luv_crusher', 'Luv Crusher', '§dLuV§r Crusher'),
                (ENGLISH, 'item.gtceu.opv_4096a_hatch', 'OpV 4096A Hatch', '§9§lOpV§r 4,096§eA§r Hatch'),
                (ENGLISH, 'item.gtceu.tool.hv_drill', '%s Drill (HV)', '%s Drill (§6HV§r)'),
                (ENGLISH, 'item.gtceu.ev_battery', 'Extreme Voltage Battery', '§5Extreme Voltage§r Battery'),
                (ENGLISH, 'block.gtceu.lv_mixer', 'Basic Mixer §r', 'Basic Mixer'),
                (ENGLISH, 'item.gtoceum_core.robot_mk_4', 'Robot MK-IV', 'Robot MK IV'),
                (ENGLISH, 'block.gtoceum_core.me_interface_iv', 'ME Interface IV', 'ME Interface IV'),
                (ENGLISH, 'block.gtoceum_core.iv_hatch.tooltip', 'For IV and 4A', 'For IV and 4 A'),
                (CHINESE, 'block.gtoceum_core.iv_hatch_64a', '64安§9IV§rME 能源仓', '64§e安§r§9IV§r ME能源仓'),
                (CHINESE, 'block.gtceu.hv_hull', 'HV 机器外壳', '§6HV§r机器外壳')):
            self.check(language, key, (text, expected))

    def test_punctuation(self):
        self.check(ENGLISH, 'a', ("Shows ‘All’ , if it's on...", 'Shows "All", if it\'s on…'),
                   ("Shows the 'Auto' mode of the machine's part", 'Shows the "Auto" mode of the machine\'s part'))
        self.check(CHINESE, 'a', ('选择"全部", 然后保存(可选)', '选择“全部”，然后保存（可选）'), ('类型: 「输入」', '类型：“输入”'),
                   ('请稍候...', '请稍候……'), ('您的机器', '你的机器'), ('倍率 = (1 + 等级) × 2', '倍率 = (1 + 等级) × 2'),
                   ('光照 = min(灯, 16)', '光照 = min(灯, 16)'), ('log₂(容量)²', 'log₂(容量)²'), ('水量 (mB) × 2', '水量 (mB) × 2'),
                   ('在 (0.5, 2) 处绘制', '在 (0.5, 2) 处绘制'))

    def test_one_sentence_has_no_period(self):
        for language, one, several, line in (
                (ENGLISH, 'Holds items', 'Holds items. Click to open', 'Uses 3.5 EU, e.g. at night'),
                (CHINESE, '可存放物品', '可存放物品。点击打开', '可存放物品，点击打开')):
            period = '.' if language == ENGLISH else '。'
            self.check(language, 'a', (one, one), (one + period, one), (several, several + period), (line, line))
            self.check(language, 'quests.tech_1.A11001.quest_desc', (one + period, one + period))
        self.check(ENGLISH, 'gtoceum_tooltips.story.mill.1', ('It turned. Then it', 'It turned. Then it'))
        self.check(ENGLISH, 'a', ('Heats to 273 K. Then it stops', 'Heats to 273 K. Then it stops.'),
                   ('Has %s K. Needs %s K', 'Has %s K. Needs %s K.'), ('Pattern A. Terminal', 'Pattern A. Terminal'))

    def test_chinese_texts_have_spaces_and_names_have_none(self):
        self.check(CHINESE, 'a',
                   ('连接ME网络后，每§f20§7刻输出§a%s§7个', '§7连接 ME 网络后，每 §f20§7 刻输出 §a%s§7 个'), ('搜索名称或ID', '搜索名称或 ID'),
                   ('每次需要%d个', '每次需要 %d 个'), ('耗能降低10%，耗时不变', '耗能降低 10%，耗时不变'),
                   ('对%s造成伤害', '对%s造成伤害'), ('潜行 + 右击', '潜行 + 右击'))
        self.check(CHINESE, 'block.a.b', ('ME 接口 III', 'ME接口III'), ('T2 ME 存储核心', 'T2 ME存储核心'))

    def test_lines_are_gray_from_their_start(self):
        self.check(ENGLISH, 'a', ('Uses §f1 A§7 while on', '§7Uses §f1 A§7 while on'), ('%s EU§7 · %s§7 left', '%s EU§7 · %s§7 left'))

    def test_a_color_goes_on_after_a_value(self):
        self.check(ENGLISH, 'a', ('§aHolds %s EU', '§aHolds %s§a EU'), ('§6§l%s of %s left', '§6§l%s§6§l of %s§6§l left'),
                   ('§7At %s%% of 5 blocks', '§7At %s%%§7 of 5 blocks'), ('§cUp to %1$s', '§cUp to %1$s'),
                   ('Uses §e%s§r of %s EU', 'Uses §e%s§r of %s EU'), ('%s §cA§a @ %s§r', '%s §cA§a @ %s§r'))

    def test_codes_and_values_stay(self):
        for text in ('%1$s %2$s%%', '{nbt {"a":1}}', 'minecraft:stone', '§a§lA§r'):
            self.check(ENGLISH, 'gtceu.placeholder_info.a', (text, text))

    def test_java_can_read_the_patterns(self):
        for rule in json.loads(style.dump()):
            for pattern in (rule['for'], rule['find']):
                re.compile(pattern, re.ASCII)
                self.assertNotRegex(pattern, r'\(\?P|\(\?\(|\\[AZz]')
            self.assertNotIn('\\', rule['replace'])


if __name__ == '__main__':
    unittest.main()
