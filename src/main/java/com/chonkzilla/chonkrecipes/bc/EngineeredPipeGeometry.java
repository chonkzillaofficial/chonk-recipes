package com.chonkzilla.chonkrecipes.bc;

import java.util.ArrayList;
import java.util.List;

import org.joml.Vector3f;

import com.google.common.collect.ImmutableList;

import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.model.ModelUtil.UvFaceData;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.client.model.MutableVertex;
import buildcraft.lib.compat.RenderCompat;
import buildcraft.lib.compat.mc2612.client.renderer.block.model.BakedQuad;
import buildcraft.lib.misc.ColourUtil;
import buildcraft.transport.BCTransportSprites;
import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseCutoutKey;
import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseTranslucentKey;
import buildcraft.transport.internal.pipe.EnumPipeColourType;
import buildcraft.transport.internal.pipe.PipeDefinition;
import buildcraft.transport.internal.pipe.PipeFaceTex;
import buildcraft.transport.pipe.Pipe;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Visual and collision geometry for the Engineered Wooden Extraction Pipe.
 * BuildCraft CE 8.0.31 / 8.0.32 has no per-definition pipe size: models and
 * boxes are hardcoded at 8/16. This builds a 10/16 housing (about 20%
 * thicker than a regular pipe) and keeps 8/16 connections so joins stay flush.
 *
 * Housing sprites are 16x16 at {@link #HOUSING_ITEM} / {@link #HOUSING_FLUID}
 * (and {@link #HOUSING_ITEM_ON} / {@link #HOUSING_FLUID_ON} when Extraction is on):
 *   face  from16(3,3,13,13)  — 10x10, maps 1:1 onto each 10/16 housing face
 *   nipple from16(4,0,12,3) / (4,13,12,16) / (0,4,3,12) / (13,4,16,12)
 *     — 8x3, maps 1:1 onto each 8/16 x 3/16 connection
 */
public final class EngineeredPipeGeometry {
    public static final Identifier HOUSING_ITEM = Identifier.fromNamespaceAndPath(
        ChonkRecipes.MODID, "block/pipe/engineered_wood_housing");
    public static final Identifier HOUSING_FLUID = Identifier.fromNamespaceAndPath(
        ChonkRecipes.MODID, "block/pipe/engineered_wood_fluid_housing");
    public static final Identifier HOUSING_ITEM_ON = Identifier.fromNamespaceAndPath(
        ChonkRecipes.MODID, "block/pipe/engineered_wood_housing_on");
    public static final Identifier HOUSING_FLUID_ON = Identifier.fromNamespaceAndPath(
        ChonkRecipes.MODID, "block/pipe/engineered_wood_fluid_housing_on");
    public static final Identifier HOUSING_DIAMOND_ITEM = Identifier.fromNamespaceAndPath(
        ChonkRecipes.MODID, "block/pipe/engineered_diamond_wood_housing");
    public static final Identifier HOUSING_DIAMOND_FLUID = Identifier.fromNamespaceAndPath(
        ChonkRecipes.MODID, "block/pipe/engineered_diamond_wood_fluid_housing");
    public static final Identifier HOUSING_DIAMOND_ITEM_ON = Identifier.fromNamespaceAndPath(
        ChonkRecipes.MODID, "block/pipe/engineered_diamond_wood_housing_on");
    public static final Identifier HOUSING_DIAMOND_FLUID_ON = Identifier.fromNamespaceAndPath(
        ChonkRecipes.MODID, "block/pipe/engineered_diamond_wood_fluid_housing_on");
    /** PipeFaceTex index used in the BC model key when Extraction is on. */
    public static final int TEX_INDEX_ON = 2;
    /** PipeFaceTex index BuildCraft's wooden pipe uses for the side it extracts from (the "_filled" side). */
    public static final int TEX_INDEX_FILLED = 1;

    /** Half-width of the housing (10/16 diameter). */
    public static final double CORE_RADIUS = 5.0 / 16.0;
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
    // 8x3 nipple strips on the dedicated housing sheet (1:1 onto a 3/16-long arm).
    private static final UvFaceData[] ARM_UVS = {
        UvFaceData.from16(4, 0, 12, 3),
        UvFaceData.from16(4, 13, 12, 16),
        UvFaceData.from16(0, 4, 3, 12),
        UvFaceData.from16(13, 4, 16, 12)
    };

    private EngineeredPipeGeometry() {}

    public static boolean isEngineeredPipe(Pipe pipe) {
        return pipe != null && pipe != Pipe.EMPTY && EngineeredPipes.isEngineered(pipe.getDefinition());
    }

    public static VoxelShape arm(Direction face, float distance) {
        if (distance <= 0.0F) {
            return Shapes.empty();
        }
        // Arm starts at the 10/16 housing face and ends where a regular BC arm would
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
        TextureAtlasSprite housing = housingSprite(key.definition, isOn(key));
        TextureAtlasSprite borderSprite = borderSprite(key);
        int argb = borderSprite == null ? -1 : (0xFF000000 | ColourUtil.getLightHex(key.colour));
        int borderR = argb >> 16 & 0xFF;
        int borderG = argb >> 8 & 0xFF;
        int borderB = argb >> 0 & 0xFF;

        for (Direction face : Direction.values()) {
            float size = key.connections[face.ordinal()];
            List<MutableQuad> templates;
            if (size <= 0.0F) {
                templates = coreFaceTemplates(face);
            } else {
                // The gray metal band at the end of the connection stub stays only on the extraction side.
                templates = new ArrayList<>(ringTemplates(face));
                List<MutableQuad> arms = armTemplates(face, size);
                templates.addAll(isExtractSide(key, face) ? arms : withoutGrayBand(arms, face));
            }
            int startIndex = quads.size();
            addQuads(templates, quads, housing);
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
        UvFaceData uvs = UvFaceData.from16(3, 3, 13, 13);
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
        // Outer 1px of the 10x10 housing face, 1:1 onto the 1/16 lip around the bore.
        addRingStrip(list, side, plane, stripCenter(side, 0, arm + lip / 2.0F), stripRadius(side, 0, lip, core * 2), UvFaceData.from16(3, 3, 13, 4));
        addRingStrip(list, side, plane, stripCenter(side, 1, arm + lip / 2.0F), stripRadius(side, 1, lip, core * 2), UvFaceData.from16(3, 12, 13, 13));
        addRingStrip(list, side, plane, stripCenter(side, 2, arm + lip / 2.0F), stripRadius(side, 2, lip, arm * 2), UvFaceData.from16(3, 4, 4, 12));
        addRingStrip(list, side, plane, stripCenter(side, 3, arm + lip / 2.0F), stripRadius(side, 3, lip, arm * 2), UvFaceData.from16(12, 4, 13, 12));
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

    /**
     * Copies of the arm quads whose outer third (the 1px gray metal band at the end of the nipple strip)
     * is textured with the neighbouring wood pixel instead, so the stub is plain wood.
     */
    private static List<MutableQuad> withoutGrayBand(List<MutableQuad> arms, Direction side) {
        List<MutableQuad> out = new ArrayList<>(arms.size());
        for (MutableQuad q : arms) {
            MutableQuad c = new MutableQuad(q);
            MutableVertex[] v = {c.vertex_0, c.vertex_1, c.vertex_2, c.vertex_3};
            float[] along = new float[4];
            float outer = Float.NEGATIVE_INFINITY, inner = Float.POSITIVE_INFINITY;
            for (int i = 0; i < 4; i++) {
                along[i] = axis(v[i], side) * axisStep(side);
                outer = Math.max(outer, along[i]);
                inner = Math.min(inner, along[i]);
            }
            for (int i = 0; i < 4; i++) {
                if (Math.abs(along[i] - outer) > 1.0E-5F) {
                    continue;
                }
                for (int j = 0; j < 4; j++) {
                    // The inner vertex on the same edge of the quad.
                    if (Math.abs(along[j] - inner) < 1.0E-5F && sameCross(v[i], v[j], side)) {
                        v[i].tex_u += (v[j].tex_u - v[i].tex_u) / 3.0F;
                        v[i].tex_v += (v[j].tex_v - v[i].tex_v) / 3.0F;
                        break;
                    }
                }
            }
            out.add(c);
        }
        return out;
    }

    private static float axis(MutableVertex v, Direction side) {
        return switch (side.getAxis()) {
            case X -> v.position_x;
            case Y -> v.position_y;
            case Z -> v.position_z;
        };
    }

    private static boolean sameCross(MutableVertex a, MutableVertex b, Direction side) {
        return switch (side.getAxis()) {
            case X -> a.position_y == b.position_y && a.position_z == b.position_z;
            case Y -> a.position_x == b.position_x && a.position_z == b.position_z;
            case Z -> a.position_x == b.position_x && a.position_y == b.position_y;
        };
    }

    public static boolean isOn(PipeBaseCutoutKey key) {
        return key != null && key.centerSprite != null
            && key.centerSprite.getCount() > 0
            && key.centerSprite.getTexture(0) == TEX_INDEX_ON;
    }

    /** True when the model key marks this side as the side the pipe extracts from (ON or OFF). */
    public static boolean isExtractSide(PipeBaseCutoutKey key, Direction face) {
        if (key == null || key.sideSprites == null) {
            return false;
        }
        PipeFaceTex tex = key.sideSprites[face.ordinal()];
        return tex != null && tex.getCount() > 0 && tex.getTexture(0) == TEX_INDEX_FILLED;
    }

    public static Identifier housingId(PipeDefinition def) {
        return housingId(def, false);
    }

    public static Identifier housingId(PipeDefinition def, boolean on) {
        if (def == EngineeredPipes.DEFINITION_FLUID) {
            return on ? HOUSING_FLUID_ON : HOUSING_FLUID;
        }
        if (def == EngineeredPipes.DEFINITION_DIAMOND_ITEM) {
            return on ? HOUSING_DIAMOND_ITEM_ON : HOUSING_DIAMOND_ITEM;
        }
        if (def == EngineeredPipes.DEFINITION_DIAMOND_FLUID) {
            return on ? HOUSING_DIAMOND_FLUID_ON : HOUSING_DIAMOND_FLUID;
        }
        return on ? HOUSING_ITEM_ON : HOUSING_ITEM;
    }

    private static TextureAtlasSprite housingSprite(PipeDefinition def, boolean on) {
        TextureAtlasSprite sprite = RenderCompat.blockSprites().apply(housingId(def, on));
        return sprite != null ? sprite : RenderCompat.blockSprites().apply(MissingTextureAtlasSprite.getLocation());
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

}
