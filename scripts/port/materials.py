# SPDX-License-Identifier: MIT
"""Ports GTOCore's elements, material flags and materials, and core's delegates for GregTech's MaterialBuilder."""
import re

from port.chemistry import bind_flags, bind_fluids, bind_materials, catalog
from port.common import CORE_JAVA, GREGTECH_JAVA, GTO_JAVA, header
from port.java import add_import, tidy_imports
from workspace import CORE, write_changed

MOVED = 'Moved from com.gtocore to dev.gtoceum.core.'
MATERIAL_CHANGES = [
    MOVED,
    "Materials are MaterialRegistryEntry holders registered through GTOCEuM Core's registrate.",
    "Uses CoreMaterialBuilder in place of GTOLib's GTOMaterialBuilder.",
    'Formulas set after buildAndRegister() are set on the builder.',
    'material(...)...buildAndRegister() chains are material(..., b -> b...): GregTech Modern runs them when the '
    'material registers.',
    'java.awt.Color values are written as hexadecimal RGB.',
    'Vajra tool types (GTOLib) are left out until the tools are ported; those materials make no tools.',
    "GTToolType.BUZZSAW is GregTech Modern 8's BUZZSAW_LV.",
    'Icon sets created inline are declared in GTOMaterialIconSet.',
    "GregTech Modern's icon sets are imported directly; GTOCore's GTOMaterialIconSet inherited them.",
]
MATERIAL_FILES = ['MagicMaterial', 'MaterialA', 'MaterialB', 'MaterialC', 'MaterialSpaceEra', 'MaterialComposite']
DECLARATION = re.compile(r'^( +)(\w+) = (material|magicMaterial)\("([a-z0-9_]+)", ("[^"]*"), b -> b([^;]*\))\);', re.M)


def bind_ores(text):
    """Keep the original declaration order, Core's field names and its translations. Mineralogy owns the builders."""
    def bind(match):
        indent, field, _, name, chinese, body = match.groups()
        if '.ore(' not in body:
            return match[0]
        return f'{indent}{field} = oreMaterial(OreMaterial.{name.upper()}, {chinese});'

    result = DECLARATION.sub(bind, text)
    if '.ore(' in result:
        raise ValueError('Review the unrecognized ore declaration before porting it to Mineralogy')
    if result != text:
        result = add_import(result, 'cc.aoii.mineralogy.gto.OreMaterial')
        result = add_import(result, 'dev.gtoceum.core.api.data.material.CoreMaterialBuilder.oreMaterial', static=True)
        result = tidy_imports(result)
    return result


def port_common(text):
    text = text.replace('BarnardaAir', 'ViridiaAir').replace('"barnarda_air"', '"viridia_air"')
    text = text.replace('"fluid.gtocore.', '"fluid.gtoceum_core.')
    return re.sub(r'^((?:package|import|import static) )com\.gtocore\.', r'\1dev.gtoceum.core.', text, flags=re.M)


def port_elements(text):
    def element(m):
        field, protons, neutrons, name, symbol = m.groups()
        english = ' '.join(word.capitalize() for word in name.split('_'))
        return (f'public static final RegistryEntry<Element, Element> {field} = '
                f'REGISTRATE.element("{name}", {protons}, {neutrons}, "{english}", "{symbol}");')

    text = re.sub(r'public static final Element (\w+) = new Element\((\d+), (\d+), -1, "([a-z0-9_]+)", "([^"]*)"\);',
                  element, text)
    text = re.sub(r'public static final Element SPACETIME = .*', 'public static final RegistryEntry<Element, Element> '
                  'SPACETIME = REGISTRATE.element("spacetime", 0, 1000, "Spacetime", "Spacetime");', text)
    text = re.sub(r'public static final Element INFINITY = .*', 'public static final RegistryEntry<Element, Element> '
                  'INFINITY = REGISTRATE.element("infinity", 100000, 100000, "Infinity", "Infinity");', text)
    if 'new Element(' in text:
        raise ValueError('Unconverted element')
    imports = ('import com.gregtechceu.gtceu.api.data.chemical.Element;\n'
               'import com.tterrag.registrate.util.entry.RegistryEntry;\n\n'
               'import static dev.gtoceum.core.CoreRegistration.REGISTRATE;\n')
    return re.sub(r'(package [^;]+;\n)(?:\s*import [^\n]+\n)+', lambda m: m[1] + '\n' + imports, text, count=1)


def port_flags(text):
    text = text.replace('.requireFlags(MaterialFlags.NO_ORE_SIFTING)', '.requireFlags(NO_ORE_SIFTING)')
    flag = ("    /** From GTO's GregTech fork: disables the purified ore sifting recipe and tag. */\n"
            '    public static final MaterialFlag NO_ORE_SIFTING = new MaterialFlag.Builder("no_ore_sifting")\n'
            '            .requireProps(PropertyKey.ORE)\n'
            '            .build();\n')
    return re.sub(r'(public final class GTOMaterialFlags \{\n)', lambda m: m[1] + '\n' + flag, text, count=1)


def port_index(text):
    text = re.sub(r'public static Material (\w+);', r'public static MaterialRegistryEntry \1;', text)
    material = 'import com.gregtechceu.gtceu.api.data.chemical.material.Material;'
    text = text.replace(material, material + '\nimport com.gregtechceu.gtceu.api.registry.registrate.entry.'
                                             'MaterialRegistryEntry;')
    calls = '\n'.join(f'        {name}.init();' for name in MATERIAL_FILES)
    return re.sub(r'public static void init\(\) \{.*?\n    \}', f'public static void init() {{\n{calls}\n    }}', text,
                  flags=re.S)


def port_materials(text):
    # Preserve the dark material color without applying it twice to the cosmic star overlay.
    text = text.replace('.iconSet(COSMIC)', '.secondaryColor(0xfefeff)\n                .iconSet(COSMIC)')
    text = text.replace('GTToolType.BUZZSAW,', 'GTToolType.BUZZSAW_LV,')
    # Outside comments only
    text = re.sub(r'^((?:(?!//).)*)\.iconSet\(new MaterialIconSet\("(\w+)"\)\)',
                  lambda m: f'{m[1]}.iconSet(GTOMaterialIconSet.{m[2].upper()})', text, flags=re.M)
    if 'GTOMaterialIconSet.' in text:
        text = add_import(text, 'dev.gtoceum.core.api.data.material.GTOMaterialIconSet')
    text = add_import(text, 'com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet.*', static=True)
    text = text.replace('import static com.gtolib.utils.register.MaterialsRegisterUtils.material;',
                        'import static dev.gtoceum.core.api.data.material.CoreMaterialBuilder.material;')
    text = text.replace('import com.gtolib.api.data.chemical.material.GTOMaterialBuilder;',
                        'import dev.gtoceum.core.api.data.material.CoreMaterialBuilder;')
    text = text.replace('GTOMaterialBuilder', 'CoreMaterialBuilder')
    text = text.replace('import com.gtolib.api.item.tool.GTOToolType;',
                        'import com.gregtechceu.gtceu.api.item.tool.GTToolType;')
    text = re.sub(r'GTOToolType\.(\w+)', r'new GTToolType[0] /* GTO: \1 */', text)
    text = text.replace('import java.awt.*;\n', '')
    text = re.sub(r'new Color\((\d+), (\d+), (\d+)\)\.getRGB\(\)',
                  lambda m: '0x%02x%02x%02x' % tuple(map(int, m.groups())), text)
    # setFormula on the registered material becomes formula on the builder
    text = re.sub(r'\.buildAndRegister\(\)\s*\.setFormula\(((?:[^()]|\([^()]*\))*)\);',
                  r'.formula(\1).buildAndRegister();', text)
    # material(...)...buildAndRegister() becomes material(..., b -> b...), which GregTech runs at registration
    builds = text.count('.buildAndRegister();')
    # Comment lines just before buildAndRegister() stay after the closing parenthesis.
    text, converted = re.subn(r'\b(material|magicMaterial)\(((?:"[^"]*",\s*)*"[^"]*")\)(.*?)((?:\n\s*//[^\n]*)*)'
                              r'\s*\.buildAndRegister\(\);', r'\1(\2, b -> b\3);\4', text, flags=re.S)
    text = re.sub(r'public static CoreMaterialBuilder magicMaterial\(String name, String cn\) \{\n'
                  r'\s*return material\(name, cn\)\.flags\(MaterialFlags\.MAGICAL\);\n\s*\}',
                  'public static MaterialRegistryEntry magicMaterial(String name, String cn,\n'
                  '                                                  UnaryOperator<CoreMaterialBuilder> definition) {\n'
                  '        return material(name, cn, b -> definition.apply(b.flags(MaterialFlags.MAGICAL)));\n'
                  '    }', text)
    if 'UnaryOperator<CoreMaterialBuilder>' in text:
        text = add_import(text, 'java.util.function.UnaryOperator')
        text = add_import(text, 'com.gregtechceu.gtceu.api.registry.registrate.entry.MaterialRegistryEntry')
    if converted != builds or '.setFormula(' in text or 'com.gtolib' in text:
        raise ValueError(f'Converted {converted} of {builds} materials, or left a GTOLib reference')
    return text


FILES = {
    'common/data/GTOElements.java': (port_elements, [
        MOVED, "Elements are registered through GTOCEuM Core's registrate.",
        'Spacetime and Infinity use plain symbols in place of formatted text components.']),
    'api/data/material/GTOMaterialFlags.java': (port_flags, [
        MOVED, "Declares NO_ORE_SIFTING, which GTO's GregTech fork adds. GregTech Modern 8 does not act on it yet."]),
    'common/data/GTOMaterials.java': (port_index, [
        MOVED, 'Material fields are MaterialRegistryEntry holders.',
        'init() runs only the material files ported so far.']),
    **{f'common/data/material/{name}.java': (port_materials, MATERIAL_CHANGES) for name in MATERIAL_FILES},
}


def builder_delegates(source):
    """Expose only the supported public overloads of GregTech's MaterialBuilder."""
    methods = {}
    signature = (r'((?:@\w+(?:\([^)]*\))?\s+)*)public (?:final )?MaterialBuilder '
                 r'(\w+)\(([^)]*)\)\s*\{')
    for m in re.finditer(signature, source):
        if re.search(r'@Deprecated\b', m[1]):
            continue
        parameters = re.sub(r'@\w+(\([^)]*\))?\s+', '', ' '.join(m[3].split()))
        methods.setdefault((m[2], parameters), '@SafeVarargs' in m[1] or '...' in parameters and '<' in parameters)
    lines = []
    for (name, parameters), safe in methods.items():
        plain = parameters
        while '<' in plain:
            plain = re.sub(r'<[^<>]*>', '', plain)
        names = [part.split()[-1] for part in plain.split(',') if part.strip()]
        lines.append(('    @SafeVarargs\n    public final ' if safe else '    public ')
                     + f'CoreMaterialBuilder {name}({parameters}) {{\n'
                       f'        return step(gt -> gt.{name}({", ".join(names)}));\n    }}\n')
    return lines


def port_builder():
    source = (GREGTECH_JAVA / 'api/data/chemical/material/MaterialBuilder.java').read_text()
    lines = builder_delegates(source)
    target = CORE_JAVA / 'api/data/material/CoreMaterialBuilder.java'
    begin, end = '    // BEGIN GENERATED DELEGATES\n', '    // END GENERATED DELEGATES\n'
    head, rest = target.read_text().split(begin)
    write_changed(target, head + begin + '\n'.join(lines) + end + rest.split(end)[1])
    return len(lines)


def port():
    fluids = set()
    # These three are bound by the hand-maintained GTMaterialExtend, separate from the ported classes.
    extended = (CORE_JAVA / 'common/data/material/GTMaterialExtend.java').read_text()
    bound = {field for field, (family, _) in catalog().items() if f'{field} = {family}.{field};' in extended}
    for path, (convert, changes) in FILES.items():
        text = convert(port_common((GTO_JAVA / path).read_text()))
        if convert is port_flags:
            text = bind_flags(text)
            changes = [*changes, "Use Chemistry's flags for its materials and generated forms."]
        if convert is port_materials:
            count = len(bound)
            text = bind_materials(text, bound)
            if len(bound) > count:
                changes = [*changes, 'Reference chemical declarations registered by GregTech Chemistry.']
                text = tidy_imports(text)
        if path.endswith('/MaterialA.java'):
            # Leave the holder assignment in registry order. AEMaterials owns the definition and AE2 forms.
            text, count = re.subn(r'(?m)^        Fluix = material\("fluix", [^;]+;',
                                  '        Fluix = AEMaterials.fluix();', text)
            if count != 1:
                raise ValueError('Expected one Fluix declaration in MaterialA')
            text = add_import(text, 'dev.gtoceum.core.ae.AEMaterials')
            changes = [*changes, 'Register Fluix through AEMaterials.']
        if path.endswith('/MaterialB.java'):
            # The base lead deposit needs Fluorite even when Core is absent. Keep Core's field for recipes.
            text, count = re.subn(r'(?m)^        Fluorite = material\("fluorite", [^;]+;',
                                  '        Fluorite = Minerals.FLUORITE;', text)
            if count != 1:
                raise ValueError('Expected one Fluorite declaration in MaterialB')
            text = add_import(text, 'cc.aoii.mineralogy.Minerals')
            changes = [*changes, "Use Mineralogy's Fluorite for calcium fluoride dust and fluid."]
        if convert is port_materials and '.ore(' in text:
            text = bind_ores(text)
            changes = [*changes, "Bind ore declarations to Mineralogy in their original order."]
        if 'GTOFluidStorageKey' in text:
            text = tidy_imports(bind_fluids(text))
            changes = [*changes, 'Bind secondary phases to GregTech Chemistry.']
        write_changed(CORE_JAVA / path, header(path, 'port-materials', changes) + text)
        for name, body in re.findall(r'\bmaterial\("([^"]+)"([^;]*?\.customStill\(\))', text):
            fluids.add(f'block/fluids/fluid.{name}' + ('_plasma' if '.plasma(' in body else ''))
    if missing := catalog().keys() - bound:
        raise ValueError(f'Missing Core bindings for {sorted(missing)}')
    # Core's artwork draws a still texture for each of these fluids.
    write_changed(CORE / 'src/artwork/fluids.txt', ''.join(f'{name}\n' for name in sorted(fluids)))
    print(f'{len(FILES)} material files, {len(fluids)} fluid textures, {port_builder()} builder methods')
