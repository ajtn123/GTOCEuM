// SPDX-License-Identifier: MIT
package dev.gtoceum.core.client.game;

import dev.gtoceum.core.common.machine.game.GameWindow;
import net.minecraft.network.RegistryFriendlyByteBuf;

/** Draws the board of one game in a square and turns the mouse and keys into moves. */
abstract class BoardView {
    static final int SIZE = 168;
    GameWindow window;

    abstract void read(RegistryFriendlyByteBuf buf);

    abstract void draw(Canvas canvas);

    boolean key(int key) { return false; }
}
