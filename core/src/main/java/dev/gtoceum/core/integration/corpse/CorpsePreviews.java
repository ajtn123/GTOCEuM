// SPDX-License-Identifier: MIT
package dev.gtoceum.core.integration.corpse;

import de.maxhenkel.corpse.corelib.CachedMap;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** CachedMap checks expiry on the next lookup. An unused preview would otherwise keep the old world alive. */
public final class CorpsePreviews {
    private static final Set<CachedMap<?, ?>> CACHES = Collections.newSetFromMap(new WeakHashMap<>());

    private CorpsePreviews() {}

    public static synchronized void track(CachedMap<?, ?> players, CachedMap<?, ?> skeletons) {
        CACHES.add(players);
        CACHES.add(skeletons);
    }

    public static synchronized void clear() {
        CACHES.forEach(CachedMap::clear);
    }
}
