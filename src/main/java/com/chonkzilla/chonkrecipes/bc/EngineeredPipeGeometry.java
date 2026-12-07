package com.chonkzilla.chonkrecipes.bc;

import java.util.ArrayList;
import java.util.List;

import org.joml.Vector3f;

import com.google.common.collect.ImmutableList;

import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.model.ModelUtil.UvFaceData;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.compat.RenderCompat;
import buildcraft.lib.compat.mc2612.client.renderer.block.model.BakedQuad;
import buildcraft.lib.misc.ColourUtil;
import buildcraft.transport.BCTransportSprites;
import buildcraft.transport.client.model.PipeBaseModelGenStandard;
import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseCutoutKey;
import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseTranslucentKey;
import buildcraft.transport.internal.pipe.EnumPipeColourType;
import buildcraft.transport.internal.pipe.PipeFaceTex;
import buildcraft.transport.pipe.Pipe;

import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Visual and collision geometry for the Engineered Wooden Extraction Pipe.
 * BuildCraft CE 8.0.31 / 8.0.32 has no per-definition pipe size: models and
 * boxes are hardcoded at 8/16. This builds a 12/16 housing around the core
 * and keeps 8/16 connections so joins to normal pipes stay flush.
 */
public final class EngineeredPipeGeometry {
    /** Half-width of the housing (12/16 diameter). */
    public static final double CORE_RADIUS = 6.0 / 16.0;
    /** Half-width of connections (8/16, same as a regular BC pipe). */
    public static final double ARM_RADIUS = 4.0 / 16.0;
    /** BuildCraft's default "connected to the block face" sentinel. */
    public static final float DEFAULT_CONNECTION = 0.25F;

    public static final VoxelShape BOX_CENTER = Shapes.box(
        0.5 - CORE_RADIUS, 0.5 - CORE_RADIUS, 0.5 - CORE_RADIUS,
        0.5 + CORE_RADIUS, 0.5 + CORE_RADIUS, 0.5 + CORE_RADIUS
    );

    private static final int[][] UVS_ROT = {
        {2, 0, 3, 3}, {0, 2, 1, 1}, {2, 0, 0, 2}, {0, 2, 2, 0}, {3, 3, 0, 2}, {1, 1, 2, 0}
    };
    // The usual 4-pixel cap strips are mostly transparent, so on a 2/16 nipple
    // they vanish. Use the solid wood/iron bar so the connection stays visible.
    private static final UvFaceData[] ARM_UVS = {
        UvFaceData.from16(4, 4, 12, 5),
        UvFaceData.from16(4, 4, 12, 5),
        UvFaceData.from16(4, 4, 12, 5),
        UvFaceData.from16(4, 4, 12, 5)
    };

    private EngineeredPipeGeometry() {}

    public static boolean isEngineeredPipe(Pipe pipe) {
        return pipe != null && pipe != Pipe.EMPTY && EngineeredPipes.isEngineered(pipe.getDefinition());
    }

    public static VoxelShape arm(Direction face, float distance) {
        if (distance <= 0.0F) {
            return Shapes.empty();
        }
        // Arm starts at the 12/16 housing face and ends where a regular BC arm would
        // (block face for the 0.25 default, or further when a custom connection extends).
        double coreFace = 0.5 + axisStep(face) * CORE_RADIUS;
        double armEnd = 0.5 + axisStep(face) * (0.25 + distance);
        double min = Math.min(coreFace, armEnd);
        double max = Math.max(coreFace, armEnd);
        double r = ARM_RADIUS;
        return switch (face.getAxis()) {
            case X -> Shapes.box(min, 0.5 - r, 0.5 - r, max, 0.5 + r, 0.5 + r);
            case Y -> Shapes.box(0.5 - r, min, 0.5 - r, 0.5 + r, max, 0.5 + r);
            case Z -> Shapes.box(0.5 - r, 0.5 - r, min, 0.5 + r, 0.5 + r, max);
        };
    }

    public static VoxelShape combined(Pipe pipe) {
        VoxelShape shape = BOX_CENTER;
        for (Direction face : Direction.values()) {
            float distance = pipe.getConnectedDist(face);
            if (distance > 0.0F) {
                shape = Shapes.or(shape, arm(face, distance));
            }
        }
        return shape;
    }

    public static VoxelShape[] faces(Pipe pipe) {
        VoxelShape[] faces = new VoxelShape[6];
        for (Direction face : Direction.values()) {
            float distance = pipe.getConnectedDist(face);
            if (distance > 0.0F) {
                faces[face.get3DDataValue()] = arm(face, distance);
            }
        }
        return faces;
    }

    /** Hit part 0 = center housing, 1-6 = connections. Matches BlockPipeHolder.computHitFacing. */
    public static int hitFacing(Vec3 clip) {
        if (clip.x > 0.5 + CORE_RADIUS + 1.0E-7D) {
            return 6;
        }
        if (clip.x < 0.5 - CORE_RADIUS - 1.0E-7D) {
            return 5;
        }
        if (clip.z > 0.5 + CORE_RADIUS + 1.0E-7D) {
            return 4;
        }
        if (clip.z < 0.5 - CORE_RADIUS - 1.0E-7D) {
            return 3;
        }
        if (clip.y > 0.5 + CORE_RADIUS + 1.0E-7D) {
            return 2;
        }
        if (clip.y < 0.5 - CORE_RADIUS - 1.0E-7D) {
            return 1;
        }
        return 0;
    }

    public static List<BakedQuad> generateCutout(PipeBaseCutoutKey key) {
        List<MutableQuad> quads = new ArrayList<>();
        TextureAtlasSprite[] spriteArray = PipeBaseModelGenStandard.SPRITES.get(key.definition);
        TextureAtlasSprite borderSprite = borderSprite(key);
        int argb = borderSprite == null ? -1 : (0xFF000000 | ColourUtil.getLightHex(key.colour));
        int borderR = argb >> 16 & 0xFF;
        int borderG = argb >> 8 & 0xFF;
        int borderB = argb >> 0 & 0xFF;

        for (Direction face : Direction.values()) {
            float size = key.connections[face.ordinal()];
            PipeFaceTex tex = size > 0.0F ? key.sideSprites[face.ordinal()] : key.centerSprite;
            List<MutableQuad> templates = size > 0.0F ? connectedTemplates(face, size) : coreFaceTemplates(face);
            int startIndex = quads.size();
            for (int i = 0; i < tex.getCount(); i++) {
                addQuads(templates, quads, sprite(spriteArray, tex, i));
                int c = tex.getColour(i);
                int r = c >> 0 & 0xFF;
                int g = c >> 8 & 0xFF;
                int b = c >> 16 & 0xFF;
                for (int q = startIndex; q < quads.size(); q++) {
                    quads.get(q).multColouri(r, g, b, 255);
                }
                startIndex = quads.size();
            }
            if (borderSprite != null) {
                addQuads(templates, quads, borderSprite);
                for (int i = startIndex; i < quads.size(); i++) {
                    quads.get(i).multColouri(borderR, borderG, borderB, 255);
                }
            }
        }

        List<BakedQuad> baked = new ArrayList<>(quads.size());
        for (MutableQuad q : quads) {
            baked.add(q.toBakedBlock());
        }
        return baked;
    }

    public static List<BakedQuad> generateTranslucent(PipeBaseTranslucentKey key) {
        if (!key.shouldRender()) {
            return ImmutableList.of();
        }
        List<MutableQuad> quads = new ArrayList<>();
        TextureAtlasSprite sprite = BCTransportSprites.PIPE_COLOUR.getSprite();
        for (Direction face : Direction.values()) {
            float size = key.connections[face.ordinal()];
            List<MutableQuad> templates = size > 0.0F
                ? connectedTemplates(face, size)
                : coreFaceTemplates(face);
            addQuads(templates, quads, sprite);
        }
        int colour = 0xFF000000 | ColourUtil.getLightHex(key.colour);
        List<BakedQuad> baked = new ArrayList<>(quads.size());
        for (MutableQuad q : quads) {
            q.colouri(colour);
            baked.add(q.toBakedBlock());
        }
        return baked;
    }

    private static List<MutableQuad> coreFaceTemplates(Direction face) {
        Vector3f center = new Vector3f(0.5F, 0.5F, 0.5F);
        Vector3f radius = new Vector3f((float) CORE_RADIUS, (float) CORE_RADIUS, (float) CORE_RADIUS);
        // The pipe texture's centre is a transparent bore, so a 12/16 face
        // sampled from that window looks like a thin cage. Use the solid
        // wood/iron bar instead so the housing reads as a bulky shell.
        UvFaceData uvs = UvFaceData.from16(0, 4, 16, 5);
        MutableQuad quad = ModelUtil.createFace(face, center, radius, uvs);
        quad.setDiffuse(quad.normalvf());
        MutableQuad[] both = new MutableQuad[] {quad, null};
        dupDarker(both);
        List<MutableQuad> list = new ArrayList<>(2);
        for (MutableQuad q : both) {
            if (q != null) {
                list.add(q);
            }
        }
        return list;
    }

    private static List<MutableQuad> connectedTemplates(Direction side, float size) {
        List<MutableQuad> list = new ArrayList<>();
        list.addAll(ringTemplates(side));
        list.addAll(armTemplates(side, size));
        return list;
    }

    /** Square ring on the housing face around the 8/16 bore, so the opening is not a solid cap. */
    private static List<MutableQuad> ringTemplates(Direction side) {
        float core = (float) CORE_RADIUS;
        float arm = (float) ARM_RADIUS;
        float lip = core - arm; // 2/16
        float plane = 0.5F + axisStep(side) * core;
        List<MutableQuad> list = new ArrayList<>(8);
        // Four strips around the 8/16 opening. UVs use the outer 2 pixels of the 12x12 face.
        UvFaceData solid = UvFaceData.from16(0, 4, 16, 5);
        addRingStrip(list, side, plane, stripCenter(side, 0, arm + lip / 2.0F), stripRadius(side, 0, lip, core * 2), solid);
        addRingStrip(list, side, plane, stripCenter(side, 1, arm + lip / 2.0F), stripRadius(side, 1, lip, core * 2), solid);
        addRingStrip(list, side, plane, stripCenter(side, 2, arm + lip / 2.0F), stripRadius(side, 2, lip, arm * 2), solid);
        addRingStrip(list, side, plane, stripCenter(side, 3, arm + lip / 2.0F), stripRadius(side, 3, lip, arm * 2), solid);
        return list;
    }

    /**
     * strip 0 = +crossA (e.g. +Y for X/Z sides, +X for Y), 1 = -crossA, 2 = +crossB, 3 = -crossB.
     * width along the long axis of the strip, thickness along the lip axis.
     */
    private static Vector3f stripCenter(Direction side, int strip, float offsetFromBore) {
        float x = 0.5F, y = 0.5F, z = 0.5F;
        float plane = axisStep(side) * (float) CORE_RADIUS;
        switch (side.getAxis()) {
            case X -> {
                x = 0.5F + plane;
                if (strip == 0) y += offsetFromBore;
                else if (strip == 1) y -= offsetFromBore;
                else if (strip == 2) z += offsetFromBore;
                else z -= offsetFromBore;
            }
            case Y -> {
                y = 0.5F + plane;
                if (strip == 0) x += offsetFromBore;
                else if (strip == 1) x -= offsetFromBore;
                else if (strip == 2) z += offsetFromBore;
                else z -= offsetFromBore;
            }
            case Z -> {
                z = 0.5F + plane;
                if (strip == 0) y += offsetFromBore;
                else if (strip == 1) y -= offsetFromBore;
                else if (strip == 2) x += offsetFromBore;
                else x -= offsetFromBore;
            }
        }
        return new Vector3f(x, y, z);
    }

    private static Vector3f stripRadius(Direction side, int strip, float lip, float longSize) {
        float hx = 0, hy = 0, hz = 0;
        float halfLong = longSize / 2.0F;
        float halfLip = lip / 2.0F;
        switch (side.getAxis()) {
            case X -> {
                if (strip == 0 || strip == 1) { hy = halfLip; hz = halfLong; }
                else { hy = halfLong; hz = halfLip; }
            }
            case Y -> {
                if (strip == 0 || strip == 1) { hx = halfLip; hz = halfLong; }
                else { hx = halfLong; hz = halfLip; }
            }
            case Z -> {
                if (strip == 0 || strip == 1) { hy = halfLip; hx = halfLong; }
                else { hy = halfLong; hx = halfLip; }
            }
        }
        return new Vector3f(hx, hy, hz);
    }

    private static void addRingStrip(List<MutableQuad> list, Direction face, float unused, Vector3f center, Vector3f radius, UvFaceData uvs) {
        MutableQuad quad = ModelUtil.createFace(face, center, radius, uvs);
        quad.setDiffuse(quad.normalvf());
        MutableQuad[] both = new MutableQuad[] {quad, null};
        dupDarker(both);
        for (MutableQuad q : both) {
            if (q != null) {
                list.add(q);
            }
        }
    }

    private static List<MutableQuad> armTemplates(Direction side, float size) {
        float core = (float) CORE_RADIUS;
        float armR = (float) ARM_RADIUS;
        float end = 0.5F + axisStep(side) * (0.25F + size);
        float start = 0.5F + axisStep(side) * core;
        float mid = (start + end) / 2.0F;
        float halfLen = Math.abs(end - start) / 2.0F;
        Vector3f center = new Vector3f(0.5F, 0.5F, 0.5F);
        Vector3f radius;
        switch (side.getAxis()) {
            case X -> {
                center.x = mid;
                radius = new Vector3f(halfLen, armR, armR);
            }
            case Y -> {
                center.y = mid;
                radius = new Vector3f(armR, halfLen, armR);
            }
            default -> {
                center.z = mid;
                radius = new Vector3f(armR, armR, halfLen);
            }
        }

        MutableQuad[] quads = new MutableQuad[8];
        int i = 0;
        for (Direction face : Direction.values()) {
            if (face.getAxis() != side.getAxis()) {
                MutableQuad quad = ModelUtil.createFace(face, center, radius, ARM_UVS[i]);
                quad.rotateTextureUp(UVS_ROT[side.ordinal()][i]);
                quad.setDiffuse(quad.normalvf());
                quads[i] = quad;
                i++;
            }
        }
        dupDarker(quads);
        List<MutableQuad> list = new ArrayList<>(8);
        for (MutableQuad q : quads) {
            if (q != null) {
                list.add(q);
            }
        }
        return list;
    }

    private static float axisStep(Direction face) {
        return face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0F : -1.0F;
    }

    private static void dupDarker(MutableQuad[] quads) {
        int half = quads.length / 2;
        for (int i = 0; i < half; i++) {
            MutableQuad from = quads[i];
            if (from != null) {
                MutableQuad to = from.copyAndInvertNormal();
                to.setCalculatedDiffuse();
                to.multColourd(0.75F);
                quads[i + half] = to;
            }
        }
    }

    private static void addQuads(List<MutableQuad> from, List<MutableQuad> to, TextureAtlasSprite sprite) {
        for (MutableQuad f : from) {
            if (f != null) {
                MutableQuad copy = new MutableQuad(f);
                copy.setSprite(sprite);
                copy.texFromSprite(sprite);
                to.add(copy);
            }
        }
    }

    private static TextureAtlasSprite borderSprite(PipeBaseCutoutKey key) {
        if (key.colour == null) {
            return null;
        }
        if (key.colourType == EnumPipeColourType.BORDER_INNER) {
            return BCTransportSprites.PIPE_COLOUR_BORDER_INNER.getSprite();
        }
        return key.colourType == EnumPipeColourType.BORDER_OUTER
            ? BCTransportSprites.PIPE_COLOUR_BORDER_OUTER.getSprite()
            : null;
    }

    private static TextureAtlasSprite sprite(TextureAtlasSprite[] array, PipeFaceTex tex, int spriteIndex) {
        int index = tex.getTexture(spriteIndex);
        if (array != null && index >= 0 && index < array.length) {
            return array[index];
        }
        return RenderCompat.blockSprites().apply(MissingTextureAtlasSprite.getLocation());
    }
}
