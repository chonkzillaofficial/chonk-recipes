package com.chonkzilla.chonkrecipes.bc;

import java.util.ArrayList;
import java.util.List;

import org.joml.Vector3f;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import buildcraft.lib.client.model.ModelUtil;
import buildcraft.lib.client.model.ModelUtil.UvFaceData;
import buildcraft.lib.client.model.MutableQuad;
import buildcraft.lib.compat.RenderCompat;
import buildcraft.lib.compat.mc2612.client.renderer.block.model.BakedQuad;
import buildcraft.transport.BCTransportPipes;
import buildcraft.transport.client.model.PipeBaseModelGenStandard;
import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseCutoutKey;
import buildcraft.transport.client.model.key.PipeModelKey;
import buildcraft.transport.internal.pipe.PipeFaceTex;
import buildcraft.transport.pipe.Pipe;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamond;

import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

/**
 * Geometry and model-key helper for Diamond Sorting Pipes upgraded with a Filter Expander.
 * Adds a chunky 10/16 metallic-diamond collar wrap around the pipe center while keeping
 * BuildCraft's normal 8/16 colored diamond arms intact (using open 8/16 bore rings on
 * connected faces so arms poke cleanly out of the collar).
 */
public final class FilterExpanderGeometry {
    /** Distinct center texture index so BuildCraft's model cache keys expanded pipes separately. */
    public static final int TEX_INDEX_EXPANDED_CENTER = 7;

    public static final Identifier WRAP_TEXTURE = Identifier.fromNamespaceAndPath(
        ChonkRecipes.MODID, "block/pipe/filter_expander_wrap");

    private static final float CORE_RADIUS = (float) EngineeredPipeGeometry.CORE_RADIUS;
    private static final float ARM_RADIUS = (float) EngineeredPipeGeometry.ARM_RADIUS;
    private static final UvFaceData WRAP_FACE_UV = UvFaceData.from16(3, 3, 13, 13);

    private FilterExpanderGeometry() {}

    public static boolean isExpandedDiamondPipe(Pipe pipe) {
        return pipe != null
            && pipe != Pipe.EMPTY
            && pipe.getBehaviour() instanceof PipeBehaviourDiamond diamond
            && ((ExpandedDiamondPipe) diamond).chonkRecipes$isExpanded();
    }

    public static boolean isExpandedDiamondKey(PipeBaseCutoutKey key) {
        if (key == null || key.centerSprite == null || key.centerSprite.getCount() <= 0) {
            return false;
        }
        if (key.definition != BCTransportPipes.diamondItem && key.definition != BCTransportPipes.diamondFluid) {
            return false;
        }
        return key.centerSprite.getTexture(0) == TEX_INDEX_EXPANDED_CENTER;
    }

    public static List<BakedQuad> generateExpandedDiamondCutout(PipeBaseCutoutKey key) {
        PipeModelKey baseModelKey = new PipeModelKey(
            key.definition,
            PipeFaceTex.get(0),
            key.sideSprites,
            key.connections,
            key.colour
        );
        List<BakedQuad> baseQuads = PipeBaseModelGenStandard.INSTANCE.generateCutout(new PipeBaseCutoutKey(baseModelKey));
        List<BakedQuad> out = new ArrayList<>(baseQuads.size() + 48);
        out.addAll(baseQuads);

        TextureAtlasSprite wrapSprite = RenderCompat.blockSprites().apply(WRAP_TEXTURE);
        if (wrapSprite == null) {
            wrapSprite = RenderCompat.blockSprites().apply(MissingTextureAtlasSprite.getLocation());
        }
        if (wrapSprite == null) {
            return out;
        }

        List<MutableQuad> wrapQuads = new ArrayList<>(24);
        for (Direction face : Direction.values()) {
            float size = key.connections[face.ordinal()];
            if (size <= 0.0F) {
                addWrapFace(wrapQuads, face, wrapSprite);
            } else {
                addWrapRing(wrapQuads, face, wrapSprite);
            }
        }
        for (MutableQuad q : wrapQuads) {
            out.add(q.toBakedBlock());
        }
        return out;
    }

    private static void addWrapFace(List<MutableQuad> out, Direction face, TextureAtlasSprite sprite) {
        Vector3f center = new Vector3f(0.5F, 0.5F, 0.5F);
        Vector3f radius = new Vector3f(CORE_RADIUS, CORE_RADIUS, CORE_RADIUS);
        addDoubleSided(out, ModelUtil.createFace(face, center, radius, WRAP_FACE_UV), sprite);
    }

    private static void addWrapRing(List<MutableQuad> out, Direction face, TextureAtlasSprite sprite) {
        float lip = CORE_RADIUS - ARM_RADIUS;
        float offset = ARM_RADIUS + lip / 2.0F;
        addDoubleSided(out, ModelUtil.createFace(face, stripCenter(face, 0, offset), stripRadius(face, 0, lip, CORE_RADIUS * 2.0F), UvFaceData.from16(3, 3, 13, 4)), sprite);
        addDoubleSided(out, ModelUtil.createFace(face, stripCenter(face, 1, offset), stripRadius(face, 1, lip, CORE_RADIUS * 2.0F), UvFaceData.from16(3, 12, 13, 13)), sprite);
        addDoubleSided(out, ModelUtil.createFace(face, stripCenter(face, 2, offset), stripRadius(face, 2, lip, ARM_RADIUS * 2.0F), UvFaceData.from16(3, 4, 4, 12)), sprite);
        addDoubleSided(out, ModelUtil.createFace(face, stripCenter(face, 3, offset), stripRadius(face, 3, lip, ARM_RADIUS * 2.0F), UvFaceData.from16(12, 4, 13, 12)), sprite);
    }

    private static void addDoubleSided(List<MutableQuad> out, MutableQuad outer, TextureAtlasSprite sprite) {
        outer.setDiffuse(outer.normalvf());
        outer.setSprite(sprite);
        outer.texFromSprite(sprite);
        out.add(outer);

        MutableQuad inner = outer.copyAndInvertNormal();
        inner.setCalculatedDiffuse();
        inner.multColourd(0.75F);
        out.add(inner);
    }

    private static float axisStep(Direction face) {
        return face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0F : -1.0F;
    }

    private static Vector3f stripCenter(Direction side, int strip, float offsetFromBore) {
        float x = 0.5F, y = 0.5F, z = 0.5F;
        float plane = axisStep(side) * CORE_RADIUS;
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
}
