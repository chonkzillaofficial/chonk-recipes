package com.chonkzilla.chonkrecipes.test;

import com.chonkzilla.chonkrecipes.bc.EngineeredPipeGeometry;
import com.chonkzilla.chonkrecipes.bc.PipeBehaviourEngineeredWood;

import net.minecraft.core.Direction;

/**
 * Shared check for the extraction-side ring: exactly the side the pipe extracts from reports
 * {@link EngineeredPipeGeometry#TEX_INDEX_FILLED} (the model keeps the gray metal band there), ON or OFF.
 * Every other side reports {@link EngineeredPipeGeometry#TEX_INDEX_ON} while ON and 0 (clear) while OFF,
 * and the centre reports the ON index only while ON. Excluded from the jar.
 */
final class EngineeredPipeTexCheck {
    private EngineeredPipeTexCheck() {}

    /** Returns null when the faces are right, otherwise a description of what is wrong. */
    static String verify(PipeBehaviourEngineeredWood b, boolean expectOn) {
        Direction dir = b.getCurrentDir();
        StringBuilder sb = new StringBuilder();
        int centre = b.getTextureData(null).getTexture(0);
        if (centre != (expectOn ? EngineeredPipeGeometry.TEX_INDEX_ON : 0)) {
            sb.append(" centre=").append(centre);
        }
        for (Direction d : Direction.values()) {
            int tex = b.getTextureData(d).getTexture(0);
            int want = d == dir && dir != null ? EngineeredPipeGeometry.TEX_INDEX_FILLED
                : (expectOn ? EngineeredPipeGeometry.TEX_INDEX_ON : 0);
            if (tex != want) {
                sb.append(' ').append(d).append('=').append(tex).append("(want ").append(want).append(')');
            }
        }
        return sb.length() == 0 ? null : "dir=" + dir + sb;
    }

    static String describe(PipeBehaviourEngineeredWood b) {
        StringBuilder sb = new StringBuilder("dir=" + b.getCurrentDir() + " on=" + b.isEnabled() + " tex[");
        for (Direction d : Direction.values()) {
            sb.append(d.name().charAt(0)).append(b.getTextureData(d).getTexture(0));
        }
        return sb.append(']').toString();
    }
}
