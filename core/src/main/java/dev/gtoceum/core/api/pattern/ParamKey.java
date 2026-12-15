// SPDX-License-Identifier: MIT
package dev.gtoceum.core.api.pattern;

/** Translation keys identifying a module and describing its effect. */
public record ParamKey(String nameKey, String descriptionKey) {

    public static ParamKey of(String nameKey, String descriptionKey) {
        return new ParamKey(nameKey, descriptionKey);
    }
}
