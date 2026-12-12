// SPDX-License-Identifier: MIT
package dev.gtoceum.core.ae;

import appeng.api.config.Settings;
import appeng.api.config.ShowPatternProviders;
import appeng.api.parts.IPartItem;
import appeng.api.storage.IPatternAccessTermMenuHost;
import appeng.api.util.IConfigManagerBuilder;
import appeng.parts.encoding.PatternEncodingTerminalPart;

/** Both standard AE menus use the same locator, inventory and saved configuration. */
public final class DualTerminal extends PatternEncodingTerminalPart implements IPatternAccessTermMenuHost {
    public DualTerminal(IPartItem<?> item) {
        super(item);
    }

    @Override
    protected void registerSettings(IConfigManagerBuilder builder) {
        super.registerSettings(builder);
        builder.registerSetting(Settings.TERMINAL_SHOW_PATTERN_PROVIDERS, ShowPatternProviders.VISIBLE);
    }
}
