// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

/**
 * Names a count of optional structure modules and describes them, as in GTOCore's GregTech fork. GTOCEuM does not
 * port optional modules yet, so a key only holds its language keys.
 */
public record ParamKey(String nameKey, String descriptionKey) {

    public static ParamKey of(String nameKey, String descriptionKey) {
        return new ParamKey(nameKey, descriptionKey);
    }
}
