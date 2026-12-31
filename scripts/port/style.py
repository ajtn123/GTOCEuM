# SPDX-License-Identifier: MIT
"""One format for the texts of core, the quests and the mods in mods/. localization/README.md describes it.

translations.py applies the rules to all texts that it converts. Each mod in mods/ also gets a copy of them, and its
build applies them to its language files. The files that a mod has from upstream stay as they are there. Both Python and
Java run the patterns, so these use only what works the same in both.
"""
import functools
import json
import re

HAN = r'[\u3400-\u9fff]'
CODES = '(?:[§&][0-9a-fk-or])*'  # Color codes, which do not show
UNITS = 'mB|EU|CWU|FE|AE|RF|XP|RPM|[kMG]?eV|[kM]?W|kPa|[kn]?m|[mnµ]?s|[AV]|AU|°C|ticks?|seconds?|minutes?|blocks?'
# Words that show that the %s before them is a number: 5 个, 20 刻
MEASURES = ('微秒|毫秒|分钟|小时|字节|线程|[个秒枚份台倍座层批件题颗张支桶]|刻(?!录)|格(?!式)|级(?!联)|次(?!数)|项(?!目)|天(?!线|文)|条(?!件)|'
            '处(?!于|理)|名(?!称|字)|种(?!子|类)|关(?!闭|卡)|年(?!代)|页(?!面)|星(?!球|系)|只(?!能|有)|块(?!状)|组(?!件|合|成)|点(?!击)|分(?!解|离|配|布)')
VALUE = (rf'(?:[A-Za-z0-9]|[+±~<>≥≤]\d|%(?:\d\$)?[,.\d]*[df]|'  # The start of a Latin word or a number, or a %s that is a number
         rf'%(?:\d\$)?s{CODES}(?: ?(?:{UNITS}|[KLt])(?!\w)| ?%%| ?(?:{MEASURES})| ?[/–×x] ?%))')
# Not inside a name such as MK1000 or DD-1672, a decimal or a color code
BEFORE_NUMBER = r'(?<![§&])(?<![\w.#,](?<![§&].))(?<![A-Za-z]-)'
PROSE = r'(?![^()]*(?:[×*+^=√]| / | - )|-?[\d.]+, )'  # What follows is not a formula or a position
FULL_WIDTH = '，。：；！？、（）“”《》【】'
# Voltage tier -> its color in GregTech and its full names
TIERS = {'ULV': ('§8', 'Ultra Low Voltage|超低压'), 'LV': ('§7', 'Low Voltage|低压'), 'MV': ('§b', 'Medium Voltage|中压'),
         'HV': ('§6', 'High Voltage|高压'), 'EV': ('§5', 'Extreme Voltage|超高压'), 'IV': ('§9', 'Insane Voltage|强导压'),
         'LuV': ('§d', 'Ludicrous Voltage|剧差压'), 'ZPM': ('§c', '(?:Zero Point Module|ZPM) Voltage|零点压'),
         'UV': ('§3', 'Ultimate Voltage|极限压'), 'UHV': ('§4', 'Ultra High Voltage|极高压'),
         'UEV': ('§a', 'Ultra Excessive Voltage|极超压'), 'UIV': ('§2', 'Ultra Immense Voltage|极巨压'),
         'UXV': ('§e', 'Ultra Extreme Voltage|极顶压'), 'OpV': ('§9§l', 'Overpowered Voltage|过载压'),
         'MAX': ('§c§l', 'Maximum Voltage|上限压')}

# Words of names that are made from IDs, such as Pcb Coolant for pcb_coolant
ACRONYMS = ('ABS ATP CFC CTAB DMAP DNA EDTA EUV FGM FPGA GUI GWCA HPCA HSLA IGBT KPBA LPG MFPC MOX MUI NHS NICH PAA PCB PCBS PEEK '
            'QD RAM REE RF RTM SDB SPS UHTC UU XP YBC II III').split()
SMALL_WORDS = 'And From Of The To With'.split()
# High-Pressure Steam and Rhodium-Plated Palladium, but not High Voltage and Advanced Reinforced Duct Tape
MEASURED = ('Pressure|Energy|Temperature|Performance|Power|Density|Speed|Purity|Quality|Strength|Frequency|Precision|Capacity|Entropy|'
            'Octane')
TREATED = ('Cracked|Doped|Plated|Coated|Reinforced|Strengthened|Stabilized|Boosted|Resistant|Permeable|Based|Rich|Filled|Emitting|Grade|'
           'Regulated')
# Semi-Fluid Generator and Self-Healing Adhesive
PREFIXES = 'Anti|Hyper|Non|Omni|Self|Semi|Ultra'
PREFIXED = 'Assembly|Entropy|Fine|Fluid|Healing|Humidifying|Lightweight|Photonic|Purpose|Reflector|Stable'
ISOTOPES = 'Calcium|Californium|Chromium|Copper|Helium|Iron|Nickel|Plutonium|Titanium|Uranium|Ytterbium|Zinc'

# What a rule is for: a pattern that is searched in "<language> <key>"
EVERYTHING = ''
ITEM = r'(?:block|item)\.(?:\w+\.[\w/]+|gtceu\.(?:tool|prospector)\.(?!replace_tool_head|usable_as)\w+)$'
NAME = (rf'(?:{ITEM}|(?:enchantment|effect|dimension|biome|planet|recipe_type|recipe_category)\.\w+\.\w+$|'
        r'(?:material|fluid|entity|tag_prefix|itemGroup|recipe_capability)\.|gtceu\.\w+$|\w+\.technology\.\w+$|'
        r'gui\.ae2\.(?:CraftingInterface|Drive|Interfaces?|MEChest|(?:Spatial)?IOPort|(?:Energy)?LevelEmitter|(?:Ex|Im)portBus\w*)$)')
NAMES = f' (?={ITEM})'  # Of blocks and items. Longer keys such as item.gtceu.lighter.platinum.tooltip hold texts.
ALL_NAMES = f' (?={NAME})'  # Also of materials, dimensions, recipe types and so on
TEXTS = f' (?!{NAME})'
# All but quests and books, whose paragraphs keep their periods
LINES = TEXTS + r'(?!quests\.\w+\.\w+\.quest_desc|ars_nouveau\.(?:page|\w+_desc\.))'
NOT_CODE = r'(?!gtceu\.placeholder)'  # GregTech's placeholders have quotes in their syntax.
NOT_MODELS = r'(?!gtceu\.machine\.\w+\.tooltip$)'  # Such as Blend-O-Matic 9001
STORIES = r'(?!gtoceum_tooltips\.story)'  # A sentence can go on in the next line.
ENGLISH, CHINESE = '^en_us', '^zh_cn'


def after(characters):
    """After one of the characters, with color codes in between or not. A lookbehind needs a fixed length."""
    return '(?:' + '|'.join(f'(?<={characters}{"[§&][0-9a-fk-or]" * codes})' for codes in range(3)) + ')'


AFTER_HAN, AFTER_CHINESE = after(HAN), after(HAN[:-1] + FULL_WIDTH + ']')
# In English. A single capital letter is a unit after a value (Heats to 273 K.) and an abbreviation after a word.
SENTENCE_END = r'(?<!^\d)(?:(?<=%s [A-Z])|(?<![A-Za-z] [A-Z]))(?<!Avg)(?<!Min)(?<!Max)(?<!e\.g)(?<!i\.e)(?<!vs)[.!?]["\')]?(?:§.)*\s'


def tier_rules(tier, color, words):
    """Rules for the names of blocks and items that have the tier in their ID. Others may have IV as a numeral."""
    names = rf'{NAMES}(?!\w+\.\w+\.(?:me_interface|speed_card)_)[\w./]*(?<![a-z0-9]){tier.lower()}(?![a-z0-9])'
    color_before, color_after = '(?<!§[0-9a-fl])(?:§[0-9a-f](?:§l)?)?', '(?:§[rf])?'
    code = rf'(?i)(?<![A-Za-z0-9_](?<!§.)){color_before}{tier}(?! Voltage)(?![A-Za-z0-9_]){color_after}'
    return (names, code, f'{color}{tier}§r'), (names, f'(?<!{HAN}){color_before}({words}){color_after}', f'{color}$1§r')


RULES = [  # (what it is for, pattern, replacement), in order
    (EVERYTHING, r'(?<=\S) {2,}(?=\S)', ' '),
    (EVERYTHING, '(?:§r){2,}', '§r'),
    (EVERYTHING, r'(?<![A-Za-z0-9])MK-(?=[IVX]+(?![A-Za-z0-9]))', 'MK '),
    (NAMES, ' +(?=§r$)', ''),
    (NAMES, '^([^§]*)§r$', '$1'),
    # §5EV§r 1,024§eA§r Laser Source Hatch
    *(rule for tier, (color, words) in TIERS.items() for rule in tier_rules(tier, color, words)),
    (NAMES, '(?<=§r) §f', ' '),
    (NAMES, r'(?<![A-Za-z0-9§,.-])(\d[\d,]*)A(?![A-Za-z0-9_])', '$1§eA§r'),
    (CHINESE + NAMES, r'(?<=\d) ?安(?![全装培])(?:§r)?', '§e安§r'),
    (NAMES, r'(?<=\d)(?=(?:\d{3})+§e[A安])', ','),
    (CHINESE + NAMES, r'^((?:§.)+\w+§r) ([\d,]+)§eA§r ?', '$2§e安§r$1'),
    (CHINESE + NAMES, '(?<=[A-Za-z]§r)(?=[A-Za-z])', ' '),
    *[(ENGLISH + ALL_NAMES, rf'(?<![A-Za-z0-9]){word.capitalize()}(?![A-Za-z0-9])', word) for word in ACRONYMS],
    *[(ENGLISH + ALL_NAMES, rf'(?<=\w ){word}(?= )', word.lower()) for word in SMALL_WORDS],
    (ENGLISH + ALL_NAMES, rf'(?<![A-Za-z])({ISOTOPES}) (\d{{1,3}})(?!\d)', '$1-$2'),
    (ENGLISH, rf'(?<![A-Za-z])Ultra (?=(?:High|Low)[ -](?:{MEASURED})(?![a-z]))', 'Ultra-'),
    (ENGLISH, rf'(?<![A-Za-z])(High|Low|Medium) (?=(?:{MEASURED}) (?:[A-Z(]|%s))', '$1-'),
    (ENGLISH, rf'(?<=[a-z%][a-z0-9])(?<!Advanced)(?<!Attenuating)(?<!Hide)(?<! of) (?=(?:{TREATED}) (?:[A-Z]|%s))', '-'),
    (ENGLISH, rf'(?<![A-Za-z])({PREFIXES}) (?=(?:{PREFIXED})(?![a-z]))', '$1-'),
    (ENGLISH, '(?<![A-Za-z])Nano Scale(?![a-z])', 'Nanoscale'),
    # The spelling of GregTech's materials, and American for the rest
    (ENGLISH, '(?<![A-Za-z])([Aa])luminum(?![a-z])', '$1luminium'),
    (ENGLISH, '(?<![A-Za-z])([Cc])esium(?![a-z])', '$1aesium'),
    (ENGLISH, '(?<![A-Za-z])([Gg])rey(?![a-z])', '$1ray'),
    (CHINESE, '(?<!鼠标)右键(?:单击|点击)', '右击'),
    (CHINESE, '(?<!鼠标)左键(?:单击|点击)', '左击'),
    (CHINESE, '单击', '点击'),
    (CHINESE, '[几机]率', '概率'),
    (CHINESE, '储存', '存储'),
    (EVERYTHING, '(?<![A-Za-z0-9])SHIFT(?![A-Za-z0-9])', 'Shift'),
    (EVERYTHING, '(?<![A-Za-z0-9])CTRL(?![A-Za-z0-9])', 'Ctrl'),
    # 10 mB/s, %s EU and 298 K, but 30K as in the name of a coolant cell
    (TEXTS, rf'(?:(?<=\d)(?<![§&]\d)|(?<=%[sd])|(?<=\$s))(?={CODES}(?:{UNITS})(?!\w))', ' '),
    (TEXTS + '(?!quests)', r'(?:(?<=\d)(?<![§&]\d)|(?<=%[sd])|(?<=\$s))(?=K(?!\w))', ' '),
    (TEXTS, r'(?<=\d) ?(?:℃|° ?C(?!\w)|C(?!\w))', ' °C'),
    (TEXTS, r'(?<=\d) ?mb(?!\w)|(?:(?<=\d)|(?<=%[sd])) ?L(?!\w)', ' mB'),
    # 1,024 for 1024. Each pass splits off three more digits.
    *[(TEXTS + NOT_CODE + NOT_MODELS, rf'{BEFORE_NUMBER}(\d+)(\d{{3}})(?=(?:,\d{{3}})*(?:x(?!\w)|(?!\w)))', '$1,$2')] * 6,
    # 3x3 blocks and 16x or x16 for multipliers and counts, but A × 2 in a formula
    (TEXTS, r'(?:(?<=\d)|(?<=%[sd])|(?<=\$s))×(?=\d|%)', 'x'),
    (TEXTS, rf'(?:(?<=^)|(?<=[\s（(：:，,；;]))×(?=\d|%)', 'x'),
    (TEXTS, rf'(?:(?<=[)）A-Za-z\d%])|(?<={HAN}))×(?=\S)|(?<=\S)×(?=[(（A-Za-z]|{HAN})', ' × '),
    # 1–10 and A → B
    (TEXTS, r'(?<=\d)(?<!\d-\d)(?<![A-Z]\d\.\d)-(?=\d+(?![\d-]))|(?<=%s)-(?=%s)|(?:(?<=\d)|(?<=%s)) ?[~～] ?(?=\d|%s)', '–'),
    (ENGLISH + TEXTS, r'(-\d+)–(?=-?\d)', '$1 to '),
    (CHINESE + TEXTS, r'(-\d+)–(?=-?\d)', '$1 至 '),
    (TEXTS, r'(?<=[\s)}）])->(?=\s)', '→'),
    # A line that goes back to gray is gray from its start. A code does not color a %s, so not for a line that starts with one.
    (TEXTS, r'^(?!%)(?=[^§]*[^§\s][^§]*§[0-9a-f].*?§7)', '§7'),
    # A code works up to the next value. The text after the value needs it again.
    *[(TEXTS, r'(§[0-9a-f](?:§[k-o])*)([^§%]*(?:%%[^§%]*)*%(?:\d\$)?[,.\d]*[sdf](?:%%)?)(?=[^§%]*[^§%\s])(?!§)', '$1$2$1')] * 6,
    (ENGLISH, '[‘’]', "'"),
    (ENGLISH, '[“”]', '"'),
    (ENGLISH + TEXTS + NOT_CODE, r'(?<![A-Za-z0-9])' + "'([^'\"\\s][^'\"\\n]*)'(?![A-Za-z])", '"$1"'),
    (ENGLISH, r'\.{3}', '…'),
    (ENGLISH, r'(?<=[\w)%"]) +(?=[,.;:!?](?:\s|$))', ''),
    (CHINESE, r'\.{3}|(?<!…)…(?!…)', '……'),
    (CHINESE, '[「『]', '“'),
    (CHINESE, '[」』]', '”'),
    (CHINESE + TEXTS + NOT_CODE, "(?<![A-Za-z0-9])'([^']*)'", '“$1”'),
    (CHINESE + TEXTS + NOT_CODE, r'(?<!\{)"([^"]*)"(?=[^"]*(?:"[^"]*"[^"]*)*$)', '“$1”'),
    (CHINESE, '您', '你'),
    (CHINESE, rf'(?:(?<=\d)|(?<=%[sd])|(?<=每)) ?({CODES})ticks?(?!\w)(?: +(?={CODES}{HAN}))?', '$1刻'),
    # Parentheses with or after Chinese, but not in a formula or the name of a chemical
    (CHINESE + r'(?! material\.)', rf'(?<![\^√×*/+=A-Za-z0-9₀-₉])\({PROSE}([^()]*{HAN}[^()]*)\)(?!\^| [×/=] )', '（$1）'),
    (CHINESE + r'(?! material\.)', rf'{AFTER_HAN} ?\({PROSE}([^()]*)\)(?!\^| [×/=] )', '（$1）'),
    (CHINESE, rf'{AFTER_CHINESE} *, *| *, *(?={CODES}{HAN})', '，'),
    *[(CHINESE, r'((?:min|max)\([^()，]*)，', '$1, ')] * 3,
    (CHINESE, rf'{AFTER_CHINESE} *; *| *; *(?={CODES}{HAN})', '；'),
    (CHINESE, rf'{AFTER_CHINESE} *: *| *: *(?={CODES}{HAN})', '：'),
    (CHINESE, rf'{AFTER_CHINESE} *!(?!=)', '！'),
    (CHINESE, rf'{AFTER_CHINESE} *\?', '？'),
    (CHINESE, rf'{AFTER_CHINESE}\.(?=\s|$)', '。'),
    (CHINESE, r'(?<=\S) +(?=[，。：；！？、）”])|(?<=[，。：；！？、（“]) +', ''),
    (CHINESE, r'(?<=[^\s·|]) +(?=（)|(?<=）) +(?![·|→])', ''),
    # Names have no space between Chinese and Latin letters or numbers, as in the game itself: ME接口III
    (CHINESE + ALL_NAMES, rf'(?<={HAN})({CODES}) +({CODES})(?=[A-Za-z0-9])', '$1$2'),
    (CHINESE + ALL_NAMES, rf'(?<=[A-Za-z0-9])(?<![§&][0-9a-fk-or])({CODES}) +({CODES})(?={HAN})', '$1$2'),
    # All other texts have one: 每 20 刻, 将 ME 接口连接到网络. A %s for a name has the spaces that the source has.
    (CHINESE + TEXTS, rf'(?<={HAN})({CODES}) *({CODES})(?={VALUE})', ' $1$2'),
    (CHINESE + TEXTS, rf'(?<=[A-Za-z0-9%°²³⁺⁻])(?<![§&][0-9a-fk-or])(?<!%s)(?<!\$s)({CODES}) *({CODES})(?={HAN})', '$1$2 '),
    (CHINESE + TEXTS, rf'(?:(?<=%s)|(?<=\$s))({CODES}) *({CODES})(?={MEASURES})', '$1$2 '),
    # One sentence has no period, several have all.
    (ENGLISH + LINES, rf'^(?![\s\S]*{SENTENCE_END})([\s\S]*[^.…])\.((?:§r)?)$', '$1$2'),
    (ENGLISH + LINES + STORIES, rf'^(?=[\s\S]*{SENTENCE_END})([\s\S]*[\w%])(?<!§\w)((?:§r)?)$', '$1.$2'),
    (CHINESE + LINES, r'^([^。！？]*)。((?:§r)?)$', '$1$2'),
    (CHINESE + LINES + STORIES, r'^(?=[\s\S]*[。！？])([\s\S]*[^。！？…：；，”）\s])(?<!§\w)((?:§r)?)$', '$1。$2'),
]


def dump():
    """The rules for the builds of the mods. port/localization.gradle reads them."""
    return json.dumps([{'for': target, 'find': pattern, 'replace': new} for target, pattern, new in RULES],
                      ensure_ascii=False, indent=1) + '\n'


@functools.cache
def compiled():
    """[(pattern of the texts, [(pattern, replacement)])] with the neighboring rules for the same texts together."""
    groups = []
    for target, pattern, new in RULES:
        if not groups or groups[-1][0].pattern != target:
            groups.append((re.compile(target, re.A), []))
        groups[-1][1].append((re.compile(pattern, re.A), re.sub(r'\$(\d)', r'\\g<\1>', new)))
    return groups


def styled(language, key, text):
    """The text with the rules applied, or a list of paragraphs."""
    if isinstance(text, list):
        return [styled(language, key, paragraph) for paragraph in text]
    for target, rules in compiled():
        if target.search(f'{language} {key}'):
            for pattern, new in rules:
                text = pattern.sub(new, text)
    return text
