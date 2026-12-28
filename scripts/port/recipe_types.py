# SPDX-License-Identifier: MIT
"""Ports GTOCore's recipe types (GTORecipeTypes) with what GregTech Modern 8's recipe type builder has.

That is IO sizes, EU direction, sound, progress bar, slot overlays, builder defaults, recipe viewer visibility and
research slots. The header of the result lists GTOLib's other options and GTOCore's edits to GregTech's own types.
"""
import re

from port.chemistry import process_types
from port.common import CORE_JAVA, GREGTECH_JAVA, GTO_JAVA, header
from port.java import argument, call, chained_calls, split_args, statements, string
from workspace import write_changed

# GregTech Modern 8 draws these as circular progress, as its own chemical bath and mixer do
CIRCULAR = {'PROGRESS_BAR_BATH': 'PROGRESS_BATH', 'PROGRESS_BAR_MIXER': 'PROGRESS_MIXER'}
# Progress bars GregTech Modern 8 renamed
RENAMED_BARS = {'PROGRESS_BAR_CIRCUIT': 'PROGRESS_CIRCUIT_ASSEMBLER'}
# Six original illustrations for processes without a registered GregTech progress bar.
CUSTOM_BARS = {'ARC_FURNACE', 'UNPACKER', 'REPLICATOR', 'RECYCLER', 'MINING_MODULE', 'DRILLING_MODULE'}
ARROWS = {'PROGRESS_BAR_ARROW', 'PROGRESS_BAR_ARROW_MULTIPLE'}
IMPLICIT_ARROWS = {'electric_implosion_compressor', 'neutron_activator', 'mana_heater', 'f1a1b'}
# Only stable input positions get permanent backgrounds. RecipeMark identifies reusable inputs after GT binds them.
INPUT_MARKS = {
    'radiation_hatch': ('RADIATION',),
    'fission_reactor': ('RADIATION',),
    'neutron_irradiation': ('SAMPLE',),
    'crystal_scan': ('CRYSTAL',),
    'data_form_density_testing': ('SAMPLE', 'SELECTOR'),
    'bio_research': ('CULTURE', 'SAMPLE'),
    'world_data_scanner': ('SELECTOR', 'CARRIER', 'SAMPLE'),
    'satellite_launch': ('SATELLITE', 'CARRIER', 'DRIVE', 'SELECTOR'),
    'cosmos_simulation': ('CARRIER',),
}
GRID_LAYOUTS = {
    'SINGLE_ROW': 'LAUNCH', 'HEAT_EXCHANGER_LAYOUT': 'HEAT_EXCHANGER', 'COMPONENT_ASSEMBLY': 'COMPONENTS',
    'WIDE_OUTPUT': 'WIDE', 'ASSEMBLY_LINE': 'ASSEMBLY', 'PRECISION_ASSEMBLER': 'PRECISION',
    'DIMENSIONAL_FOCUS_ENGRAVING_ARRAY': 'ENGRAVING',
}
DETAILS = {
    'dimensionally_transcendent_plasma_forge': 'plasmaForge', 'cosmos_simulation': 'simulation',
    'drawing': 'drawing', 'water_purification_plant': 'purification', 'elemental_resonance': 'resonance',
}
# GT loops a recipe sound for the whole working state. Use a running press instead of a repeated explosion.
MACHINE_LOOPS = {'electric_implosion_compressor', 'dimensionally_transcendent_plasma_forge', 'super_particle_collider'}
# Keep the electrical crackle for arcs, lasers, plasma and discharges. Match other uses to their mechanisms.
ARC_REPLACEMENTS = {
    'ASSEMBLER': ('nanites_integrated_processing_center', 'three_dimensional_printer', 'microgravity_nanofabrication'),
    'BATH': ('water_purification_plant', 'mana_garden'),
    'BOILER': ('dehydrator',),
    'CENTRIFUGE': ('plasma_centrifuge',),
    'CHEMICAL': ('fuel_refining', 'dissolution_treatment', 'biochemical_extraction'),
    'COMPUTATION': ('world_data_scanner', 'cosmos_simulation', 'space_probe_surface_reception', 'dyson_sphere'),
    'ELECTROLYZER': ('fuel_cell_energy_release', 'plasma_extraction'),
    'FORGE_HAMMER': ('nano_forge', 'rarity_forge'),
    'FURNACE': ('liquefaction_furnace', 'reaction_furnace'),
    'MOTOR': ('physical_vapor_deposition',),
    'REPLICATOR': ('element_copying', 'mass_fabricator', 'block_conversion', 'aggregation_device',
                   'quantum_force_transformer', 'molecular_transformer', 'terra_plate'),
    'SCIENCE': ('transcending_crafting', 'decay_hastener', 'industrial_altar', 'runic_altar'),
    'TURBINE': ('fission_reactor', 'hyper_reactor', 'advanced_hyper_reactor'),
}
# prepareBuilder bodies that only set GregTech builder values
SIMPLE_PREPARE = re.compile(r'\w+ -> \w+(\.(EUt|duration)\([\w.\[\] ]+\))+')
SINGLE_ARG_CALLS = {'setMaxIOSize', 'setEUIO', 'setXEIVisible', 'setHasResearchSlot'}
# Types that need other slots than GTOCore's: item inputs, item outputs, fluid inputs, fluid outputs
SIZES = {
    'COSMOS_SIMULATION_RECIPES': '1, 120, 3, 24',  # Cosmic element plus the Eye's two startup gases.
    # The selector, a value of its own in GTOCore, is an item input here.
    'BEAM_POLARIZE_RECIPES': '1, 0, 1, 0',
    'WORLD_DATA_SCANNER_RECIPES': '3, 1, 2, 0',  # Next to the data stick and the dust.
    'SATELLITE_LAUNCH_RECIPES': '4, 1, 1, 0',
    'ELVEN_PORTAL_RECIPES': '2, 1, 0, 0',  # For the Hero Medal trades.
    # Laureril's precursor automation includes the sixteen-rune Runerock recipe. Bifrost Perm takes a fluid.
    'MANA_INFUSER_RECIPES': '18, 1, 1, 0',
}

CHANGES = [
    "Moved from com.gtocore to dev.gtoceum.core. Recipe types register through GTOCEuM Core's registrate, under "
    "gtoceum_core, with GregTech Modern 8's recipe type builder. Names are data, so the Chinese names are not repeated "
    'here.',
    "Progress bars and slot overlays use GregTech Modern 8's UI layout builder. The bath and mixer bars "
    'are circular, as GregTech Modern 8\'s own are. Slot overlays name their slots: GTOCore\'s "last slot" overlays '
    "become ranges over the recipe type's slots.",
    "Visible types with a generic arrow or no explicit bar use an illustrated Core progress strip.",
    "RecipeLayouts arranges ordinary and half-cell ingredients. RecipeDetails shows temperature, spools, tiers "
    "and resonance. RecipeMark supplies fixed and content-dependent slot backgrounds.",
    "Three Core machine loops and process-specific GregTech sounds replace the explosion, the two upstream "
    "recordings and uses of ARC outside electrical processes.",
]
BODY = '''\
package dev.gtoceum.core.common.data;

import brachy.modularui.drawable.progress.CircularProgressDrawable;
import cc.aoii.chemistry.recipe.ChemicalProcess;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.registry.registrate.builder.GTRecipeTypeBuilder;
import com.gregtechceu.gtceu.api.registry.registrate.entry.GTRecipeTypeEntry;
import com.gregtechceu.gtceu.common.data.GCYMRecipeTypes;
import com.gregtechceu.gtceu.common.data.GTRecipeTypes;
import com.gregtechceu.gtceu.common.data.GTSoundEntries;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import dev.gtoceum.core.common.recipe.RecipeDetails;
import dev.gtoceum.core.common.recipe.RecipeLayouts;
import dev.gtoceum.core.common.recipe.RecipeMark;

import static com.gregtechceu.gtceu.common.data.GTRecipeTypes.*;
import static dev.gtoceum.core.CoreRegistration.REGISTRATE;

@SuppressWarnings("unused")
public final class GTORecipeTypes {

    private GTORecipeTypes() {}

    /** GTOCore's group for its magic recipe types. */
    public static final String MAGIC = "magic";

    // GregTech's recipe types, under the names GTOCore's recipes use
%s

%s

    // Per-job extraction plans never enter the recipe lookup index.
    public static final GTRecipeTypeEntry ENCAPSULATED_JOB = register("encapsulated_job", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(81, 27, 81, 27)
            .setXEIVisible(false)
            .register();

    public static final GTRecipeTypeEntry EXTRACTION_JOB = register("extraction_job", MULTIBLOCK)
            .setEUIO(IO.IN)
            .setMaxIOSize(2, 4, 1, 25)
            .setXEIVisible(false)
            .register();

    public static void init() {}

    private static GTRecipeTypeBuilder register(String name, ChemicalProcess process) {
        return process.builder(REGISTRATE, name);
    }

    private static GTRecipeTypeBuilder register(String name, String group) {
        return REGISTRATE.recipeType(name, group);
    }
}
'''


def method_calls(chain):
    """Splits a builder chain into (name, argument text) pairs."""
    calls = []
    while m := re.match(r'\s*\.(\w+)\(', chain):
        arguments = argument(chain, m[0])
        calls.append((m[1], re.sub(r'\s+', ' ', arguments).strip()))
        chain = chain[m.end() + len(arguments) + 1:]
    if chain.strip():
        raise ValueError(f'Unparsed chain end: {chain}')
    return calls


class RecipeTypes:
    def __init__(self):
        textures = (GREGTECH_JAVA / 'common/mui/GTGuiTextures.java').read_text()
        self.progress_bars = set(re.findall(r'ProgressBarTextureSet (PROGRESS_\w+) ', textures))
        self.overlays = set(re.findall(r'\b(\w+_OVERLAY\w*) =', textures))
        self.gregtech = {name: set(re.findall(r'public (?:static final|final static) GTRecipeTypeEntry (\w+)',
                                              (GREGTECH_JAVA / f'common/data/{name}.java').read_text()))
                         for name in ('GTRecipeTypes', 'GCYMRecipeTypes')}
        self.sounds = set(re.findall(r'SoundEntry>? (\w+) ',
                                     (GREGTECH_JAVA / 'common/data/GTSoundEntries.java').read_text()))
        self.declarations, self.aliases, self.edits = [], [], []
        self.custom_bars, self.left_out = {}, {}

    def overlay(self, args, sizes, field):
        """GTOCore's setSlotOverlay(isOutput, isFluid, [isLast], texture) as a GregTech Modern 8 UI call."""
        *flags, texture = split_args(args)
        texture = texture.removeprefix('GuiTextures.')
        if texture == 'SLOT':
            return ''  # a plain slot
        if texture not in self.overlays:
            self.left_out.setdefault(f'setSlotOverlay ({texture})', []).append(field)
            return ''
        output, fluid, *last_only = (flag == 'true' for flag in flags)
        last = sizes[output + 2 * fluid] - 1
        first = last if last_only == [True] else 0
        if last_only == [False]:
            last -= 1
        if last < first:
            return ''
        slots, plural = (f'{first}', '') if first == last else (f'{first}, {last}', 's')
        return (f'.set{"Fluid" if fluid else "Item"}Slot{plural}Overlay(IO.{"OUT" if output else "IN"}, {slots}, '
                f'GTGuiTextures.{texture})')

    def progress(self, args, field, recipe):
        texture = split_args(args)[0].split('.')[-1]
        if texture in ARROWS:
            return f'.setProgressBar(ProgressBarTextures.bar("{recipe}"))'
        if texture in CIRCULAR:
            textures = f'GTGuiTextures.{CIRCULAR[texture]}'
            return (f'.setProgressBarSupplier((l, v, m) -> new CircularProgressDrawable()'
                    f'.emptyTexture({textures}[0]).filledTexture({textures}[1]).clockwise().asWidget().value(v))')
        name = RENAMED_BARS.get(texture, 'PROGRESS_' + texture.removeprefix('PROGRESS_BAR_'))
        if name in self.progress_bars:
            return f'.setProgressBar(GTGuiTextures.{name})'
        custom = texture.removeprefix('PROGRESS_BAR_')
        if custom not in CUSTOM_BARS:
            raise ValueError(f'Unknown progress bar {texture}')
        self.custom_bars.setdefault(custom, []).append(field)
        return f'.setProgressBar(ProgressBarTextures.{custom})'

    def add_alias(self, field, init):
        """GregTech's own type under GTOCore's name."""
        gt_class, gt_type = re.match(r'\(+RecipeType\) (GTRecipeTypes|GCYMRecipeTypes)\.(\w+)', init).groups()
        if gt_type not in self.gregtech[gt_class]:
            raise ValueError(f'GregTech Modern 8 lacks {gt_class}.{gt_type}')
        self.aliases.append(f'    public static final GTRecipeTypeEntry {field} = {gt_class}.{gt_type};')
        if edits := chained_calls(init.split(gt_type, 1)[1]):
            self.edits.append(f'{gt_type} ({", ".join(edits)})')

    def add(self, field, init):
        helper, args, chain = call(init)
        recipe = string(args[0])
        group = args[-1]
        if helper == 'halfReactionType':
            group = 'MULTIBLOCK'
        calls = method_calls(chain)
        if field in SIZES:
            calls = [(name, SIZES[field] if name == 'setMaxIOSize' else arg) for name, arg in calls]
        if field == 'SATELLITE_LAUNCH_RECIPES':
            calls = [(name, arg) for name, arg in calls if name != 'setXEIVisible']  # Surveys are visible.
        sizes = [int(size) for size in split_args(dict(calls).get('setMaxIOSize', '0, 0, 0, 0'))]
        builder, ui, panels = [], '', []
        if helper == 'halfReactionType':
            panels.append('.customRecipeTypeUI(RecipeLayouts.HALF_REACTION)')
        for name, arg in calls:
            if name == 'setSound' and recipe in MACHINE_LOOPS:
                builder.append(f'.setSound(REGISTRATE.sound("{recipe}").register())')
            elif name == 'setSound' and arg.removeprefix('GTSoundEntries.') in self.sounds:
                if arg == 'GTSoundEntries.ARC':
                    sound = next((key for key, ids in ARC_REPLACEMENTS.items() if recipe in ids), 'ARC')
                    arg = f'GTSoundEntries.{sound}'
                builder.append(f'.setSound({arg})')
            elif name in SINGLE_ARG_CALLS or name == 'prepareBuilder' and SIMPLE_PREPARE.fullmatch(arg):
                builder.append(f'.{name}({arg})')
            elif name == 'setProgressBar':
                ui += self.progress(arg, field, recipe)
            elif name == 'setSlotOverlay':
                ui += self.overlay(arg, sizes, field)
            elif name == 'setSlotLayout':
                panels.append(f'.customRecipeTypeUI(RecipeLayouts.{GRID_LAYOUTS[arg.split(".")[-1]]})')
            elif name == 'setUiBuilder':
                detail = 'coil' if arg.endswith('COIL_UI') else DETAILS[recipe]
                panels.append(f'.addRecipeUIModifier(RecipeDetails::{detail})')
            elif name == 'addDataInfo' and arg in {'TEMPERATURE', 'COIL'} and 'setUiBuilder' in dict(calls):
                continue  # RecipeDetails displays the temperature and matching coils together.
            elif helper == 'halfReactionType' and (name == 'setPlaceholderEnergy' or
                                                   name == 'addDataProperty' and 'CONVERTED_ENERGY' in arg):
                continue  # The viewer shows what the charged fluid stores, or what the fuel contributes.
            else:
                self.left_out.setdefault(name, []).append(field)
        if recipe in IMPLICIT_ARROWS and 'setProgressBar' not in dict(calls):
            ui += f'.setProgressBar(ProgressBarTextures.bar("{recipe}"))'
        for i, mark in enumerate(INPUT_MARKS.get(recipe, ())):
            if i >= sizes[0]:
                raise ValueError(f'Missing item input {i} on {recipe}')
            panels.append(f'.setItemSlotOverlay(IO.IN, {i}, RecipeMark.{mark}.overlay)')
        if ui or panels:
            additions = ''.join(f'\n                    {line}' for line in panels)
            builder.append(f'.UI(b -> b{ui}{additions})')
        factory = f'register("{recipe}", {group})'
        if spec := process_types().get(field):
            power = dict(calls).get('setEUIO', 'IO.NONE').removeprefix('IO.')
            if spec != (recipe, group, power, ', '.join(map(str, sizes))):
                raise ValueError(f'Check transferred process limits for {field}')
            factory = f'register("{recipe}", ChemicalProcess.{field.removesuffix("_RECIPES")})'
            builder = [line for line in builder if not line.startswith(('.setEUIO(', '.setMaxIOSize('))]
        self.declarations.append(
            f'    public static final GTRecipeTypeEntry {field} = {factory}'
            + ''.join(f'\n            {line}' for line in [*builder, '.register();']))


def port():
    path = 'common/data/GTORecipeTypes.java'
    source = re.sub(r'public static final (?:GTRecipeType|RecipeType) ', 'public static final TypeEntry<X> ',
                    (GTO_JAVA / path).read_text())
    types = RecipeTypes()
    for _, field, init in statements(source, 'TypeEntry'):
        if field in ('LARGE_VOID_MINER_RECIPES', 'RANDOM_ORE_RECIPES'):
            continue  # The replacement controllers mine placed blocks at linked sites.
        (types.add_alias if init.startswith('(') else types.add)(field, init)
    changes = CHANGES + [
        'GregTech Chemistry supplies the chemical process types. Core retains sounds and recipe displays.',
        ('Original GTOCEuM progress bars:', types.custom_bars),
        ("Only the options GregTech Modern 8's builder has are ported. Left out until their features:",
         types.left_out),
        "GTOCore's names for GregTech's recipe types are aliases of GregTech Modern 8's entries.",
        ("GTOCore's edits to GregTech's own recipe types are left out until GregTech Modern 8 can take them:",
         {'GregTech recipe types': types.edits})]
    write_changed(CORE_JAVA / path, header(path, 'port-recipe-types', changes)
                  + BODY % ('\n'.join(types.aliases), '\n\n'.join(types.declarations)))
    print(f'{len(types.declarations)} recipe types')
