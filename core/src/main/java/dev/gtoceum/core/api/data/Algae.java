// Ported from GTOCore (https://github.com/GregTech-Odyssey/GTOCore-Main) at 7c444ff686aa021e231d4e7dcb3a5aa85b1e25d5.
// Source: src/main/java/com/gtocore/api/data/Algae.java
// Required Notice: Copyright GregTech Odyssey (https://github.com/GregTech-Odyssey)
// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Changes: Moved from com.gtocore to dev.gtoceum.core. Keeps only the light each alga absorbs, in the order of
// AlgaeFarmMachine.algae().
package dev.gtoceum.core.api.data;

public enum Algae {
    BlueAlgae(170, 180, 10),
    BrownAlgae(10, 140, 240),
    GoldAlgae(80, 70, 190),
    GreenAlgae(180, 40, 220),
    RedAlgae(40, 200, 230);

    public final int redAbsorption;
    public final int greenAbsorption;
    public final int blueAbsorption;

    Algae(int red, int green, int blue) {
        redAbsorption = red;
        greenAbsorption = green;
        blueAbsorption = blue;
    }

    public int getColor() {
        return redAbsorption << 16 | greenAbsorption << 8 | blueAbsorption;
    }

    public int[] absorption() {
        return new int[] { redAbsorption, greenAbsorption, blueAbsorption };
    }
}
