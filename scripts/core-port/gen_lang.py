"""Generates GTOCEuM Core's English and Simplified Chinese language files from GTOCore's sources.

Usage: python gen_lang.py <GTOCore-Main checkout> <GTOCEuM core/ directory>

Writes localization/gtoceum_core/en_us.json and zh_cn.json, which core's build packs into its jar.

GTOCore keeps its texts in code: the material builder calls carry the Chinese names, and data/lang has addCNEN(key,
cn, en) calls. Item and block names, their summary tooltips and other keys come from GTOCore's generated language
files. The output files hold texts from GTOCore, so they keep GTOCore's license (see core/NOTICE-GTO.md).
English material names follow GregTech Modern's rule (each word of the registry path capitalized) unless the material
names one.
"""
# SPDX-License-Identifier: MIT
import json
import pathlib
import re
import sys

sys.path.insert(0, str(pathlib.Path(__file__).parent))
from java_source import write_changed  # noqa: E402

GTO = pathlib.Path(sys.argv[1]) / 'src/main/java/com/gtocore'
CORE = pathlib.Path(sys.argv[2])
JAVA = CORE / 'src/main/java/dev/gtoceum/core'
# All of GTOCEuM's language files live in localization/<namespace>/; core's build packs them into its jar.
OUT = CORE.parent / 'localization/gtoceum_core'
GENERATED_LANG = pathlib.Path(sys.argv[1]) / 'src/generated/resources/assets/gtocore/lang'
NS = 'gtoceum_core'


def english(name):
    return ' '.join(w.capitalize() for w in name.split('_'))


def java_string(literal):
    return json.loads('"' + literal + '"')


def materials(en, zh):
    call = re.compile(r'\b(?:material|magicMaterial)\("([a-z0-9_]+)",\s*"((?:[^"\\]|\\.)*)"(?:,\s*"((?:[^"\\]|\\.)*)")?,')
    for path in sorted((JAVA / 'common/data/material').glob('*.java')):
        for name, second, third in call.findall(path.read_text(encoding='utf-8')):
            key = f'material.{NS}.{name}'
            if third:
                en[key], zh[key] = java_string(second), java_string(third)
            else:
                en[key], zh[key] = english(name), java_string(second)


def gto_lang():
    """addCNEN(key, cn, en) calls in GTOCore's data/lang."""
    call = re.compile(r'addCNEN\("([^"]+)",\s*"((?:[^"\\]|\\.)*)",\s*"((?:[^"\\]|\\.)*)"\)')
    texts = {}
    for path in sorted((GTO / 'data/lang').glob('*.java')):
        for key, cn, en in call.findall(path.read_text(encoding='utf-8')):
            texts[key] = (java_string(cn), java_string(en))
    return texts


def generated_lang():
    """GTOCore's generated language files, as {key: (cn, en)}."""
    en = json.loads((GENERATED_LANG / 'en_us.json').read_text(encoding='utf-8'))
    zh = json.loads((GENERATED_LANG / 'zh_cn.json').read_text(encoding='utf-8'))
    return {key: (zh[key], en[key]) for key in en if key in zh}


def items(en, zh, generated):
    """Names and summary tooltips of the items in core's GTOItems."""
    source = (JAVA / 'common/data/GTOItems.java').read_text(encoding='utf-8')
    item_ids = re.findall(r'\b(?:item|builder|battery|drone|ulvCover)\("([a-z0-9_]+)"', source)
    # CoreItems.circuits: <name>_<tier> for each tier between two of GregTech's
    tiers = ['ULV', 'LV', 'MV', 'HV', 'EV', 'IV', 'LuV', 'ZPM', 'UV', 'UHV', 'UEV', 'UIV', 'UXV', 'OpV', 'MAX']
    for name, low, high in re.findall(r'\bcircuits\("([a-z0-9_]+)", GTValues\.(\w+), GTValues\.(\w+)', source):
        item_ids += [f'{name}_{tier.lower()}' for tier in tiers[tiers.index(low):tiers.index(high) + 1]]
    for tier in tiers[1:]:
        for amps in (1, 4):
            key = f"item.{NS}.{tier.lower()}_{'4a_' if amps == 4 else ''}wireless_energy_receive_cover"
            en[key] = f'{tier} {amps}A Wireless Energy Receiver'
            zh[key] = f'{tier} {amps}A 无线能源接收器'
    for item_id in item_ids:
        if item_id == 'reinforced_echo_shard':
            continue  # Local replacement named with the other pack-specific items below.
        for suffix in ('', '.tooltip'):
            gto_key = f'item.gtocore.{item_id}{suffix}'
            if gto_key in generated:
                key = f'item.{NS}.{item_id}{suffix}'
                zh[key], en[key] = generated[gto_key]
            elif not suffix:
                raise KeyError(f'GTOCore names no item {item_id}')


def blocks(en, zh, generated):
    """Names and summary tooltips of the blocks in core's GTOBlocks."""
    source = (JAVA / 'common/data/GTOBlocks.java').read_text(encoding='utf-8')
    block_ids = re.findall(r'\b(?:casing|glass|active|stone|sand|block|cleanroomFilter|wirelessUnit)\("([a-z0-9_]+)"', source)
    block_ids += [t.lower() + '_hermetic_casing' for t in re.findall(r'\bhermetic\(GTValues\.(\w+)', source)]
    block_ids += [c.lower() + '_coil_block' for c in re.findall(r'\bcoil\(CoilType\.(\w+)', source)]
    for block_id in block_ids:
        for suffix in ('', '.tooltip'):
            gto_key = f'block.gtocore.{block_id}{suffix}'
            if gto_key in generated:
                key = f'block.{NS}.{block_id}{suffix}'
                zh[key], en[key] = generated[gto_key]
            elif not suffix:
                raise KeyError(f'GTOCore names no block {block_id}')


def machines(en, zh, generated):
    """Names of the machines the core's ported definitions register, from GTOCore's generated language files, or
    from the Chinese name the definition carries and the registry name. The machines are those
    copy_machine_models.py copied models for."""
    call = re.compile(r'\b(?:multiblock|machine)\("([a-z0-9_]+)",\s*"((?:[^"\\]|\\.)*)"')
    chinese = {}
    chinese.update(stellar_computing_components='星际计算组件', stellar_cooling_components='星际冷却组件')
    chinese.update(wireless_energy_interface='ME EU 输入接口', me_grid_supply='ME 电网供电器')
    for tier in ('LV', 'MV', 'HV', 'EV', 'IV', 'LuV', 'ZPM', 'UV', 'UHV', 'UEV', 'UIV', 'UXV', 'OpV', 'MAX'):
        chinese[tier.lower() + '_me_eu_output'] = tier + ' ME EU 输出接口'
    chinese.update(me_craft_pattern_part_machine='ME 合成样板仓')
    chinese.update(road_of_heaven='通天之路', mega_se_mining='巨型太空电梯资源采集模块',
                   mega_se_assembler='巨型太空电梯组装模块', mega_se_assembly_line='太空电梯装配线')
    for tier in ('hv', 'ev', 'iv'):
        chinese[tier + '_drone_hatch'] = tier.upper() + ' 无人机仓'
    for path in sorted((JAVA / 'common/data').rglob('*.java')):
        chinese.update(call.findall(path.read_text(encoding='utf-8')))
    outputs = CORE.parent / 'scripts/core-port/outputs/copy_machine_models.txt'
    model = re.compile(r'^src/main/resources/assets/gtoceum_core/models/block/machine/([a-z0-9_]+)\.json$')
    names = [m[1] for m in map(model.match, outputs.read_text(encoding='utf-8').splitlines()) if m]
    for name in names:
        key, gto_key = f'block.{NS}.{name}', f'block.gtocore.{name}'
        if name.endswith('_parallel_hatch'):
            tier = name.split('_')[0].upper().replace('OPV', 'OpV')
            zh[key], en[key] = tier + '并行控制仓', tier + ' Parallel Control Hatch'
        elif gto_key in generated:
            zh[key], en[key] = generated[gto_key]
        elif name in chinese:
            zh[key], en[key] = java_string(chinese[name]), english(name)
        else:
            raise KeyError(f'GTOCore names no machine {name}')


def tag_prefixes(en, zh, texts):
    source = (JAVA / 'api/data/tag/GTOTagPrefix.java').read_text(encoding='utf-8')
    names = set(re.findall(r'(?:tagPrefix|component|target)\("([a-z_]+)"', source))
    names |= set(re.findall(r'"tag_prefix\.gtoceum_core\.([a-z_]+)"', source))
    hosts = (JAVA / 'api/space/PlanetaryMaterials.java').read_text(encoding='utf-8')
    names.update(body.lower() + '_stone' for body in re.findall(r'case (\w+) -> Set.of', hosts))
    for name in sorted(names):
        cn, english_name = texts[f'tagprefix.{name}']
        key = f'tag_prefix.{NS}.{name}'
        en[key], zh[key] = english_name, cn


def keys_used_in_core(en, zh, texts):
    """GTOCore keys that core code uses under its own namespace, such as tooltips."""
    used = set()
    for path in JAVA.rglob('*.java'):
        used |= set(re.findall(r'"(gtoceum_core\.[a-z0-9_.]+)"', path.read_text(encoding='utf-8')))
    for key in sorted(used):
        gto_key = 'gtocore.' + key[len(NS) + 1:]
        if gto_key in texts:
            zh[key], en[key] = texts[gto_key]
    # Death messages that keep GTOCore's names, because the damage types' message IDs name them
    for path in JAVA.rglob('*.java'):
        for key in re.findall(r'"(death\.attack\.[a-z0-9_.]+)"', path.read_text(encoding='utf-8')):
            zh[key], en[key] = texts[key]


def fluids(en, zh, generated):
    """Names of the fluids in core's GTOFluids, with their blocks and buckets, and of the effects in GTOEffects."""
    source = (JAVA / 'common/data/GTOFluids.java').read_text(encoding='utf-8')
    for name in re.findall(r'\bfluid\("([a-z0-9_]+)"', source):
        if name == 'cryo_fuel':
            for kind in ('block', 'fluid'):
                en[f'{kind}.{NS}.{name}'], zh[f'{kind}.{NS}.{name}'] = 'Cryogenic Rocket Fuel', '低温火箭燃料'
            en[f'item.{NS}.cryo_fuel_bucket'], zh[f'item.{NS}.cryo_fuel_bucket'] = 'Cryogenic Rocket Fuel Bucket', '低温火箭燃料桶'
            continue
        for kind, key_id in (('block', name), ('fluid', name), ('item', name + '_bucket')):
            zh[f'{kind}.{NS}.{key_id}'], en[f'{kind}.{NS}.{key_id}'] = generated[f'{kind}.gtocore.{key_id}']
    source = (JAVA / 'common/data/GTOEffects.java').read_text(encoding='utf-8')
    for name in re.findall(r'\.register\("([a-z0-9_]+)"', source):
        zh[f'effect.{NS}.{name}'], en[f'effect.{NS}.{name}'] = generated[f'effect.gtocore.{name}']


def recipe_types(en, zh, generated):
    """Names of the recipe types in core's GTORecipeTypes, which also name their default recipe categories.
    GTOCore's generated language files have them as gtceu.<name>; GregTech Modern 8 reads recipe_type.<ns>.<name>."""
    source = (JAVA / 'common/data/GTORecipeTypes.java').read_text(encoding='utf-8')
    generated['gtceu.encapsulated_job'] = ('封装产线', 'Packaged production line')
    generated['gtceu.extraction_job'] = ('资源采集作业', 'Resource extraction')
    for name in re.findall(r'\bregister\("([a-z0-9_]+)"', source):
        zh[f'recipe_type.{NS}.{name}'], en[f'recipe_type.{NS}.{name}'] = generated[f'gtceu.{name}']


def fluid_keys(en, zh):
    call = re.compile(r'key\(\(?"([a-z_]+)"\)?,\s*"((?:[^"\\]|\\.)*)",\s*"((?:[^"\\]|\\.)*)"\)')
    source = (GTO / 'common/data/GTOFluidStorageKey.java').read_text(encoding='utf-8')
    for name, cn, english_name in call.findall(source):
        key = f'{NS}.fluid.{name}'
        en[key], zh[key] = java_string(english_name), java_string(cn)


def ae_integration(en, zh):
    labels = {
        'block.gtoceum_core.ancient_reactor_core': ("Ancient Reactor Core", "远古反应核"),
        'block.gtoceum_core.ancient_return_anchor': ("Return to the Overworld", "返回主世界"),
        'gtoceum_core.ae.reactor': ("In the Overworld, surround the core with four steel blocks and place diamond blocks at the four corners.", "在主世界中，将钢块放在核心四周，在四角摆放钻石块。"),
        'gtoceum_core.ae.no_landing': ("The destination needs solid ground and two clear blocks above it.", "目的地需要坚实的地面及其上方两格空位。"),
        'item.gtoceum_core.frozen_pearl': ("Frozen Pearl", "冰冻珍珠"),
        'gtoceum_core.crafted_energy_cell': ("Creative Energy Cell (Inert)", "创造能源元件（无供电功能）"),
        'item.gtoceum_core.pygro_sample': ("Pygro Sample", "星际猪灵样本"),
        'item.gtoceum_core.pygro_brute_sample': ("Pygro Brute Sample", "星际猪灵蛮兵样本"),
        'item.gtoceum_core.mogler_sample': ("Mogler Sample", "星际疣猪兽样本"),
        'item.gtoceum_core.sulfur_creeper_sample': ("Sulfur Creeper Sample", "硫磺苦力怕样本"),
        'item.gtoceum_core.me_2in1_terminal': ("ME 2-in-1 Terminal", "ME 2合1终端"),
        'item.gtoceum_core.wireless_facility_terminal': ("Wireless ME Facility Management Terminal", "无线 ME 设施管理终端"),
        'item.gtoceum_core.tesseract_target_marker': ("Tesseract Target Marker", "超立方体目标标记器"),
        'item.gtoceum_core.me_disk': ("ME Storage Disk", "ME 存储磁盘"),
        'item.gtoceum_core.pattern_wildcard': ("ME Pattern Wildcard", "ME 样板通配符"),
        'block.gtoceum_core.me_catalyst_pattern_buffer_v2': ("ME Catalyst Pattern Buffer", "ME 催化剂样板仓"),
        'block.gtoceum_core.me_wildcard_pattern_buffer_v2': ("ME Wildcard Pattern Buffer", "ME 通配符样板仓"),
        'block.gtoceum_core.crafting_cpu_interface': ("Crafting CPU Interface", "合成 CPU 接口"),
        'block.gtoceum_core.me_super_computer_core': ("ME Super Computer Core", "ME 超级计算机核心"),
        'block.gtoceum_core.me_wireless_access_control': ("ME Wireless Access Control", "ME 无线访问控制器"),
        'block.gtoceum_core.me_disk_box': ("ME Disk Box", "ME 磁盘箱子"),
        'block.gtoceum_core.me_disk_storage': ("ME Disk Storage", "ME 磁盘存储器"),
        'block.gtoceum_core.me_storage_access_hatch': ("ME Storage Access Hatch", "ME 存储访问仓"),
        'gtoceum_core.ae.array': ("Attach one ME Storage Access Hatch, a hermetic casing and GT input buses. Place storage components in the buses.", "连接一个 ME 存储访问仓、密封机械方块和输入总线。在总线中放入存储组件。"),
        'block.gtoceum_core.advanced_tesseract': ("Advanced Tesseract", "高级超立方体"),
        'gtoceum_core.ae.storm': ("A solar storm is blocking this connection.", "太阳风暴阻断了此连接。"),
        'gtoceum_core.ae.denied': ("You do not have permission to use this network.", "你没有使用此网络的权限。"),
        'gtoceum_core.ae.private': ("Only the owner has wireless access. Sneak-use to share with your team.", "仅所有者可无线访问。潜行使用以共享给队伍。"),
        'gtoceum_core.ae.team': ("Wireless access is shared with your team. Sneak-use to stop sharing.", "无线访问已共享给队伍。潜行使用以停止共享。"),
        'gtoceum_core.ae.structure': ("Place one CPU interface, tiered glass and a bank of crafting storage cores against the controller. A parallel hatch is optional.", "在主机旁放置一个 CPU 接口、分级玻璃和相连的合成存储核心。可选配并行仓。"),
        'gtoceum_core.ae.cpu': ("%s bytes per job · %s patterns per step · %s threads · %s busy", "每个任务 %s 字节 · 每轮 %s 个样板 · %s 线程 · %s 个忙碌"),
        'gtoceum_core.ae.routes': ("%s destinations. Sneak-use with an empty hand to take the marker.", "%s 个目标。潜行空手使用取出标记器。"),
        'gtoceum_core.ae.marked': ("%s destinations · %s (%s)", "%s 个目标 · %s（%s）"),
        'gtoceum_core.ae.disk': ("Disk usage %s / %s bytes. Sneak-use with an empty hand to eject.", "已用 %s / %s 字节。潜行空手使用弹出磁盘。"),
        'gtoceum_core.ae.order_missing': ("Check missing materials and request craftable ones", "检查缺失材料并请求可合成的材料"),
        'gtoceum_core.ae.order': ("Order missing inputs from this pattern", "请求此样板缺少的输入材料"),
        'gtoceum_core.ae.encode': ("Switch to pattern encoding", "切换到样板编码"),
        'gtoceum_core.ae.manage': ("Manage patterns on this network", "管理网络中的样板"),
        'gtoceum_core.ae.next_page': ("Next Universal Terminal page", "切换至万能终端的下一页"),
        'key.ae2.wireless_gto_facility_terminal': ("Open Wireless ME Facility Management Terminal", "打开无线 ME 设施管理终端"),
        'gtoceum_core.ae.next': ("Select the next pattern provider", "选择下一个样板供应器"),
        'gtoceum_core.ae.send': ("Encode and send to the selected provider", "编码并发送至所选供应器"),
        'gtoceum_core.ae.batch': ("Encode one copy for each visible provider", "为每个可见供应器编码一份样板"),
        'gtoceum_core.ae.provider': ("Provider %s / %s · %s", "供应器 %s / %s · %s"),
        'gtoceum_core.ae.sent': ("Delivered %s patterns", "已发送 %s 个样板"),
        'gtoceum_core.ae.no_provider': ("No available pattern provider", "没有可用的样板供应器"),
        'gtoceum_core.ae.no_orders': ("No additional craftable materials needed", "无需再合成材料"),
        'gtoceum_core.ae.unavailable': ("%s × %s cannot be ordered automatically", "无法自动请求 %s × %s"),
        'gtoceum_core.ae.wildcard': ("Use a single wildcard as the input or output of a processing pattern. The attached machine supplies matching recipes.", "将通配符单独设为处理样板的输入或输出。连接的机器提供匹配配方。"),
        'gtoceum_core.ae.exclusions': ("Excluded materials %s", "已排除材料 %s"),
        'gtoceum_core.ae.excluded': ("Excluded %s from wildcard patterns", "已从通配符样板中排除 %s"),
        'gtoceum_core.ae.included': ("Allowed %s in wildcard patterns", "已在通配符样板中允许 %s"),
        'gtoceum_core.ae.catalyst': ("Place reusable catalysts in the shared slots. Leave them out of the encoded inputs.", "将可重复使用的催化剂放入共享槽，不要将其编码为样板输入。"),
    }
    labels[f'{NS}.ae.interface_page'] = ("ME Interface page %s/4", "ME 接口第 %s/4 页")
    labels[f'{NS}.drone.launch'] = ("Maintenance drone deployed within %s blocks", "维护无人机已部署，范围 %s 格")
    labels[f'{NS}.drone.recall'] = ("Maintenance drone recalled", "维护无人机已召回")
    labels[f'{NS}.miner.fluid.0'] = ("Ignore fluid sources", "忽略流体源")
    labels[f'{NS}.miner.fluid.1'] = ("Collect fluid sources", "收集流体源")
    labels[f'{NS}.miner.fluid.2'] = ("Void fluid sources", "销毁流体源")
    for suffix in ('ii', 'iii', 'iv', 'v'):
        labels[f'block.{NS}.me_interface_{suffix}'] = (f'ME Interface {suffix.upper()}', f'ME 接口 {suffix.upper()}')
    for tier, size in enumerate((1, 4, 16, 64, 256), 1):
        labels[f'block.{NS}.t{tier}_me_storage_core'] = (f'T{tier} ME Storage Core', f'T{tier} ME 存储核心')
        labels[f'block.{NS}.t{tier}_crafting_storage_core'] = (
            f'T{tier} Crafting Storage Core', f'T{tier} 合成存储核心')
        labels[f'item.{NS}.cell_component_{size}m'] = (f'{size}M ME Storage Component', f'{size}M ME 存储组件')
    for key, (english_name, chinese_name) in labels.items():
        en[key], zh[key] = english_name, chinese_name


def core_ui(en, zh):
    """Texts of core's own machine screens. The priority texts are GTO's GregTech fork's output priority texts; the
    high speed mode texts join GTOCore's mode label and on and off texts; the gravity texts label the gravity hatch's
    toggle; the module text names a structure module that a recipe type needs."""
    labels = {
        f'{NS}.gui.output_priority': ("Multiblock Output Priority", "多方块产出优先级"),
        f'{NS}.gui.program.follow': ("Follow controller mode", "跟随控制器模式"),
        f'{NS}.galaxy.solar': ("Solar System", "太阳系"),
        f'{NS}.galaxy.proxima_centauri': ("Proxima Centauri", "比邻星系"),
        f'{NS}.galaxy.barnarda': ("Barnard’s Star", "巴纳德星系"),
        f'{NS}.galaxy.none': ("Outside known star systems", "未知星系"),
        f'{NS}.condition.galaxy': ("Requires %s", "需要位于%s"),
        f'{NS}.space.discovered': ("%s (tier %s) — discovered", "%s（等级 %s）已发现"),
        f'{NS}.space.unknown': ("%s (tier %s) — undiscovered", "%s（等级 %s）未发现"),
        f'{NS}.space.drive': ("Requires a tier %s or higher rocket drive", "需要 %s 级或更高级的火箭引擎"),
        f'{NS}.space.survey': ("%s (tier %s) — survey circuit %s", "%s（等级 %s）— 探测电路 %s"),
        f'{NS}.space.survey_help': (
            "Use a scan satellite, blank chip, matching drive and fuel in the Satellite Control Center. Scan the chip in your team's scanner, then fit the drive to your rocket.",
            "在卫星控制中心放入行星扫描卫星、空白芯片、对应等级的引擎和燃料。用团队的扫描仪读取产出的芯片，再将引擎装到火箭上。"),
        f'{NS}.space.foreign': ("This station belongs to another team", "该空间站属于其他团队"),
        f'{NS}.space.conversion': ("Requires a powered orbital energy conversion module", "需要已供电的空间站高能转换调配舱"),
        f'{NS}.multiblock.magnetic_fluid_generator.extension': ("Magnetohydrodynamic Accelerator Channel", "磁流体加速通道"),
        f'{NS}.multiblock.magnetic_fluid_generator.extension.desc': ("Raises base parallelism to 64 and doubles fuel duration", "基础并行提高到64，燃料持续时间翻倍"),
        f'{NS}.line.recorded': ("Recorded %s", "已记录 %s"),
        f'{NS}.line.center': ("Encapsulator address saved", "已保存产线封装者地址"),
        f'{NS}.line.connected': ("Execution module connected", "执行模块已连接"),
        f'{NS}.line.unavailable': ("Check the team, active recipe, structure and data stick", "请检查队伍、运行中的配方、结构和数据棒"),
        f'{NS}.machine.sensor.invert.enabled': ("Inverted redstone control", "反转红石控制"),
        f'{NS}.machine.sensor.invert.disabled': ("Normal redstone control", "正常红石控制"),
        f'{NS}.multiblock.compound_extreme_cooling_unit.wings': ("Plasma Condensing Wings", "等离子冷凝翼"),
        f'{NS}.multiblock.compound_extreme_cooling_unit.wings.desc': ("Required for plasma condensing mode", "等离子冷凝模式需要搭建冷凝翼"),
        f'{NS}.space.station': ("Modules %s/%s · Environment %s · Dock %s · Ready %s", "舱段 %s/%s · 环境 %s · 对接 %s · 就绪 %s"),
        f'{NS}.space.no_link': ("Check team ownership, power, matching X/Z coordinates and landing clearance", "请检查团队归属、供电、上下端的 X/Z 坐标和着陆空间"),
        f'{NS}.space.processor': ("%s CWU/t   %s to %s EU/t   %s cooling required", "%s CWU/t   %s 到 %s EU/t   需要 %s 冷却"),
        f'{NS}.space.cooler': ("%s cooling   up to %s mB/t of HPCA coolant   %s EU/t", "%s 冷却   最多 %s mB/t 高性能计算阵列冷却液   %s EU/t"),
        f'{NS}.space.hazard_solar': ("Solar exposure! Seal your suit and power a QuarkTech chestplate (2,048 EU/s).", "太阳辐射！请穿戴密封太空服和已充电的夸克胸甲（每秒 2,048 EU）。"),
        f'{NS}.space.hazard_ring': ("Ring radiation! Seal your suit and power a NanoMuscle or QuarkTech chestplate (512 EU/s).", "土星环辐射！请穿戴密封太空服和已充电的纳米或夸克胸甲（每秒 512 EU）。"),
        f'{NS}.space.hazard_help': ("Wear a sealed suit. Saturn Ring needs powered NanoMuscle or QuarkTech chest armor. The Solar Surface and its orbit require powered QuarkTech.", "请穿戴密封太空服。土星环需要已充电的纳米或夸克胸甲。太阳表面及其轨道需要已充电的夸克胸甲。"),
        f'{NS}.space.hazard_temperature': ("Extreme temperature! Seal your suit or enter a pressurized room.", "极端温度！请穿戴密封太空服或进入供氧舱。"),
        f'{NS}.space.no_collection': ("No collection recipe for this drone and circuit", "此无人机和电路组合没有采集配方"),
        f'{NS}.space.dyson_distance': ("   Distance %s   %s ticks per launch   %s CWU/t", "   距离 %s   每次发射 %s 刻   %s CWU/t"),
        f'{NS}.space.dyson_status': ("%s   %s/%s launches   %s%% damage   %s EU/t", "%s   已发射 %s/%s   损坏 %s%%   %s EU/t"),
        f'{NS}.space.dyson_access': ("Requires exclusive use of this galaxy's Dyson sphere", "需要独占当前星系的戴森球"),
        f'{NS}.space.probe_sky': ("Requires a clear 9×9 sky above the receiver in orbit", "需要在轨道上，接收器上方 9×9 范围无遮挡"),
        f'{NS}.space.no_ores': ("No ore veins in this dimension", "当前维度没有矿脉"),
        f'{NS}.space.storage_backlog': ("Waiting for ME storage to accept the previous ore batch", "等待 ME 存储接收上一批矿石"),
        f'{NS}.space.mana_pool': ("Place a Mana Pool with free space two blocks below the controller", "请在控制器下方两格放置有剩余容量的魔力池"),
        f'{NS}.space.map': ("Star map", "星图"),
        f'{NS}.space.map_solar': ("Solar System", "太阳系"),
        f'{NS}.space.map_proxima_centauri': ("Proxima Centauri", "比邻星系"),
        f'{NS}.space.map_barnarda': ("Barnarda", "巴纳德星系"),
        f'{NS}.space.map_team': ("Team surveys  %s / %s", "团队探测  %s / %s"),
        f'{NS}.space.map_crew': ("Installed drive  T%s", "已安装引擎  T%s"),
        f'{NS}.space.map_survey': ("Survey circuit %s  ·  T%s drive", "探测电路 %s  ·  T%s 引擎"),
        f'{NS}.space.map_launch': ("Scan satellite, blank chip and 16,000 mB of %s. Scan the returned chip.", "使用扫描卫星、空白芯片和 16,000 mB %s。扫描返回的芯片。"),
        f'{NS}.space.map_ring': ("Sealed suit + NanoMuscle or QuarkTech chest (512 EU/s)", "密封太空服和纳米肌肉或夸克科技胸甲（512 EU/秒）"),
        f'{NS}.space.map_solar_suit': ("Sealed suit + QuarkTech chest (2,048 EU/s)", "密封太空服和夸克科技胸甲（2,048 EU/秒）"),
        f'{NS}.space.map_equipped': ("Drive and modules ready", "引擎和模块已就绪"),
        f'{NS}.space.map_radius': ("Star distance  %s AU", "距恒星  %s 天文单位"),
        f'{NS}.space.map_power': ("Full sphere  %s CWU/t", "满载戴森球  %s CWU/t"),
        f'{NS}.space.map_home': ("Home world", "母星"),
        f'{NS}.space.map_here': ("You are here", "当前位置"),
        f'{NS}.space.map_seal': ("Carry a sealed suit and oxygen.", "携带密封太空服和氧气。"),
        f'{NS}.space.map_progression': ("Space research", "太空研究"),
        f'{NS}.space.map_research_complete': ("✓ %s", "✓ %s"),
        f'{NS}.space.map_research_pending': ("○ %s", "○ %s"),
        f'{NS}.space.map_no_quests': ("See /gto_research tree for prerequisites.", "使用 /gto_research tree 查看前置条件。"),
        f'{NS}.space.workspace': ("Requires an adjacent docking module on a powered orbital station", "需要相邻的已供电轨道空间站对接舱"),
        f'{NS}.space.cable': ("Requires UV power, %s nanotube spools and a surface with an orbit", "需要 UV 供电、%s 个纳米管线轴和有轨道的星球表面"),
        f'{NS}.space.lift': ("Requires a running elevator with a tier %s power module or better", "需要连接运行中的太空电梯及至少 %s 级动力模块"),
        f'{NS}.space.module': ("Requires %s", "需要%s"),
        f'item.{NS}.reinforced_echo_shard': ("Reinforced Echo Shard", "强化回响碎片"),
        f'item.{NS}.planet_data_chip': ("Blank Planet Data Chip", "空白星球数据芯片"),
        f'item.{NS}.debris_deflector': ("Debris Deflector", "碎片偏转器"),
        f'item.{NS}.thermal_radiation_shield': ("Thermal and Radiation Shield", "隔热防辐射护盾"),
        f'item.{NS}.rocket_drive_8': ("Interstellar Drive (Tier 8)", "星际引擎（8 级）"),
        f'{NS}.space.gas': ("Circuit %s — %s mB of %s", "电路 %s — %s mB %s"),
        f'{NS}.space.no_gas': ("No orbital gas recipes", "没有轨道气体采集配方"),
        f'{NS}.gui.program.unformed': ("Connect to a giant electrochemical workstation to select a mode", "连接巨型电化学工作站后可选择模式"),
        f'{NS}.gui.output_priority.desc': ("Higher values receive multiblock outputs first", "数值越大，越先接收多方块的产出"),
        f'{NS}.gui.turbine.high_speed_mode.enabled': ("High Speed Mode: On", "高速模式: 打开"),
        f'{NS}.gui.turbine.high_speed_mode.disabled': ("High Speed Mode: Off", "高速模式: 关闭"),
        f'{NS}.gui.gravity_hatch.strong_gravity.enabled': ("Gravity: Strong (100)", "重力: 强 (100)"),
        f'{NS}.gui.gravity_hatch.strong_gravity.disabled': ("Gravity: Zero (0)", "重力: 无 (0)"),
        # GTOCore's gtceu.recipe.cleanroom.3
        f'{NS}.recipe.cleanroom_law.display_name': ("Absolute Clean", "绝对超净间"),
        f'{NS}.issue.module_required.desc': ("This recipe needs the %s built.", "本配方需要搭建%s。"),
    }
    for key, (english_name, chinese_name) in labels.items():
        en[key], zh[key] = english_name, chinese_name


def main():
    en, zh = {}, {}
    generated = generated_lang()
    branches = (JAVA / 'api/research/ResearchBranches.java').read_text(encoding='utf-8')
    nodes = set(re.findall(r'ResearchNode\.register\("(\w+)"', branches))
    for source, (cn, english_name) in generated.items():
        if source.startswith('gtocore.research.tag.'):
            key = source.replace('gtocore.', NS + '.', 1)
            zh[key], en[key] = cn, english_name
        elif source.startswith('gtocore.technode.') and source.split('.')[-1] in nodes:
            key = f"{NS}.research.{source.split('.')[-1]}"
            zh[key], en[key] = f'需要研究 {cn}', f'Requires research in {english_name}'
            title = f"{NS}.technology.{source.split('.')[-1]}"
            zh[title], en[title] = cn, english_name
    en[f'{NS}.research.capacity'] = 'Research data %s / %s bytes'
    for key, english_name, chinese in [
        ('title', 'Research', '研究'), ('ready', 'Available', '可研究'), ('all', 'All technologies', '所有科技'),
        ('refresh', 'Refresh', '刷新'), ('details', 'Details and recipes', '详情与配方'),
        ('start', 'Start', '开始'), ('cancel', 'Cancel job', '取消任务'), ('done', 'Unlocked', '已解锁'),
        ('no_center', 'No team data center', '队伍没有数据中心'), ('locked', 'Requirements pending', '条件未满足'),
        ('scanned', 'Scanned %s', '已扫描 %s'), ('scan', 'Scan for discount %s', '扫描以降低算力需求 %s'),
        ('carrier', 'Carrier %s', '载体 %s'),
    ]:
        en[f'{NS}.tree.{key}'], zh[f'{NS}.tree.{key}'] = english_name, chinese
    en[f'{NS}.hatch.duration'] = 'Recipe duration %s%%'
    zh[f'{NS}.hatch.duration'] = '配方耗时 %s%%'
    en[f'{NS}.beam.required'] = 'Beam %s–%s nm at intensity %s or higher'
    en[f'{NS}.restricted_machine'] = 'Requires %s'
    en[f'{NS}.forge.uruium'] = 'Stellar forging requires Uruium coils'
    zh[f'{NS}.forge.uruium'] = '恒星锻造需要超级热熔线圈'
    zh[f'{NS}.restricted_machine'] = '需要%s'
    zh[f'{NS}.beam.required'] = '光束 %s–%s nm，强度至少 %s'
    en[f'{NS}.wireless.channel'] = 'Wireless channel %s'
    en[f'{NS}.grid.empty'] = 'No active storage arrays. Look at a connected ME power port.'
    zh[f'{NS}.grid.empty'] = '没有可用的能源存储阵列。请看向已连接的 ME 电力接口。'
    en[f'{NS}.grid.flow'] = 'ME grid · last 20 ticks    In %s EU    Out %s EU'
    zh[f'{NS}.grid.flow'] = 'ME 电网 · 最近 20 刻    输入 %s EU    输出 %s EU'
    en[f'{NS}.grid.count'] = '%s arrays    %s / %s'
    zh[f'{NS}.grid.count'] = '%s 座存储阵列    %s / %s'
    zh[f'{NS}.wireless.channel'] = '无线频道 %s'
    en[f'{NS}.flotation.repeat'] = 'Repeat recipes across threads %s'
    zh[f'{NS}.flotation.repeat'] = '多线程重复配方 %s'
    for key, ion_en, ion_zh in (
            ('electrolyte', 'Electrolyte %s', '电解质 %s'), ('required', 'Requires %s × %s', '消耗 %s × %s'),
            ('produced', 'Produces %s × %s', '生成 %s × %s'), ('WATER', 'Water', '水系'),
            ('ORGANIC', 'Organic', '有机系'), ('MOLTEN_SALT', 'Molten salt', '熔盐'),
            ('SUPERCRITICAL_FLUID', 'Supercritical fluid', '超临界流体'), ('IONIC_LIQUID', 'Ionic liquid', '离子液体'),
            ('PROTON', 'H⁺', 'H⁺'), ('CHLORIDE', 'Cl⁻', 'Cl⁻'), ('SODIUM', 'Na⁺', 'Na⁺'),
            ('RHODIUM', 'Rh³⁺', 'Rh³⁺'), ('BERYLLIUM', 'Be²⁺', 'Be²⁺'), ('CUPRIC', 'Cu²⁺', 'Cu²⁺'),
            ('TITANIUM3', 'Ti³⁺', 'Ti³⁺'), ('HYDROXIDE', 'OH⁻', 'OH⁻'),
            ('GOLD_CHLORIDE', 'Gold chloride (−1)', '氯金酸根 (−1)'),
            ('SUPERCRITICAL_OXYGEN', 'Supercritical oxygen (−2)', '超临界氧 (−2)'),
            ('ANIMIUM', 'Animium (−1)', '灵魂离子 (−1)')):
        en[f'{NS}.ions.{key}'] = ion_en
        zh[f'{NS}.ions.{key}'] = ion_zh
    en[f'{NS}.heat.minimum'] = 'Thermal contact or coil at least %s K'
    zh[f'{NS}.heat.minimum'] = '导热仓或线圈温度至少为 %s K'
    en[f'{NS}.heat.below'] = 'Thermal contact below %s K'
    zh[f'{NS}.heat.below'] = '导热仓温度低于 %s K'
    zh[f'{NS}.research.capacity'] = '研究数据 %s / %s 字节'
    en[f'{NS}.research.local_template'] = 'Record on %s. Use a data access hatch or a powered data bank.'
    zh[f'{NS}.research.local_template'] = '使用%s记录模板。放入数据访问仓或供电的数据银行。'
    en[f'{NS}.research.bank_template'] = 'Record on %s. Connect a powered data bank with an optical cable.'
    zh[f'{NS}.research.bank_template'] = '使用%s记录模板。用光缆连接供电的数据银行。'
    texts = generated | gto_lang()
    materials(en, zh)
    tag_prefixes(en, zh, texts)
    fluid_keys(en, zh)
    keys_used_in_core(en, zh, texts)
    items(en, zh, generated)
    blocks(en, zh, generated)
    machines(en, zh, generated)
    fluids(en, zh, generated)
    recipe_types(en, zh, generated)
    ae_integration(en, zh)
    core_ui(en, zh)
    for tier in range(1, 8):
        key = f'item.{NS}.rocket_drive_{tier}'
        en[key], zh[key] = f'Rocket Drive (Tier {tier})', f'火箭引擎（{tier} 级）'
    for body, cn in {
        'moon': '月球', 'mars': '火星', 'venus': '金星', 'mercury': '水星', 'ceres': '谷神星',
        'io': '木卫一', 'ganymede': '木卫三', 'enceladus': '土卫二', 'titan': '土卫六', 'pluto': '冥王星',
        'saturn_ring': '土星环', 'glacio': '霜原星', 'solar_surface': '太阳表面', 'barnarda_c': '巴纳德C',
    }.items():
        key = f'item.{NS}.{body}_data_chip'
        en[key], zh[key] = english(body) + ' Data Chip', cn + '数据芯片'
    en[f'itemGroup.{NS}.block'], zh[f'itemGroup.{NS}.block'] = 'GTOCEuM Core | Blocks', 'GTOCEuM 核心 | 方块'
    en[f'itemGroup.{NS}.item'], zh[f'itemGroup.{NS}.item'] = 'GTOCEuM Core | Items', 'GTOCEuM 核心 | 物品'
    en[f'itemGroup.{NS}.machine'], zh[f'itemGroup.{NS}.machine'] = 'GTOCEuM Core | Machines', 'GTOCEuM 核心 | 机器'
    # Preserve registry IDs and saves while describing the new ME endpoints.
    for key in list(en):
        if 'wireless_' not in key:
            continue
        en[key] = en[key].replace('Wireless Energy', 'ME Energy').replace('Wireless Dynamo', 'ME Dynamo')
        if key in zh:
            zh[key] = zh[key].replace('无线能源', 'ME 能源').replace('无线动力', 'ME 动力')
    for name, english_name, chinese_name in (
            ('wireless_energy_interface', 'ME EU Input Interface', 'ME EU 输入接口'),
            ('wireless_energy_substation', 'ME Energy Storage Array', 'ME 能源存储阵列'),
            ('wireless_dimension_repeater', 'ME Energy Monitor', 'ME 能源监视器'),
            ('me_grid_supply', 'ME Grid Power Supply', 'ME 电网供电器')):
        key = f'block.{NS}.{name}'
        en[key], zh[key] = english_name, chinese_name
    for tier in ('LV', 'MV', 'HV', 'EV', 'IV', 'LuV', 'ZPM', 'UV', 'UHV', 'UEV', 'UIV', 'UXV', 'OpV', 'MAX'):
        en[f'block.{NS}.{tier.lower()}_me_eu_output'] = tier + ' ME EU Output Interface'
    OUT.mkdir(parents=True, exist_ok=True)
    for name, data in (('en_us', en), ('zh_cn', zh)):
        text = json.dumps(dict(sorted(data.items())), ensure_ascii=False, indent=2) + '\n'
        write_changed(OUT / f'{name}.json', text)
    missing = [k for k in en if k.startswith(NS + '.') and k not in zh]
    print(f'{len(en)} keys; missing Chinese: {missing}')


main()
