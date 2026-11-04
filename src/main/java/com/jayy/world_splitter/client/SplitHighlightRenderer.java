package com.jayy.world_splitter.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.jayy.world_splitter.index.Items;
import com.jayy.world_splitter.split.ChunkSplits;
import com.jayy.world_splitter.split.Split;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

public class SplitHighlightRenderer
{
    private static final float P = 0.0625f; // size of 1 pixel
    private static Direction lastHighlightedSplitFace = null;
    private static BlockPos lastHighlightedTarget = null;
    private static boolean validSplitLocationHighlighted = false;

    public static void onRenderBlockHighlight(RenderHighlightEvent.Block event)
    {
        Player player = Minecraft.getInstance().player;
        if (player == null || !player.getMainHandItem().is(Items.SPLITTING_AXE.get()))
        {
            return;
        }

        BlockHitResult hit = event.getTarget();
        BlockPos pos = hit.getBlockPos();
        PoseStack poseStack = event.getPoseStack();
        Vec3 cameraPos = event.getCamera().getPosition();

        Direction splitFace = getClosestFace(hit);

        if (splitFace == hit.getDirection()) // don't split on front face
        {
            validSplitLocationHighlighted = false;
        }
        else if (lastHighlightedSplitFace != splitFace || lastHighlightedTarget != pos)
        {
            lastHighlightedTarget = pos;
            lastHighlightedSplitFace = splitFace;
            validSplitLocationHighlighted = Split.areAdjacentHitboxesTouchingForSplit(event.getCamera().getEntity().level(),pos,splitFace);
        }

        VertexConsumer buffer = event.getMultiBufferSource().getBuffer(RenderType.debugQuads());

        if (validSplitLocationHighlighted)
        {
            float r,g,b;
            if (existingSplitHighlighted(event.getCamera().getEntity().level()))
            {
                r = 0.0f;
                g = 0.0f;
                b = 1.0f;
            }
            else
            {
                r = 1.0f;
                g = 0.0f;
                b = 0.0f;
            }
            poseStack.pushPose();

            double x = pos.getX() - cameraPos.x;
            double y = pos.getY() - cameraPos.y;
            double z = pos.getZ() - cameraPos.z;
            poseStack.translate(x,y,z);
            SplitHighlightRenderer.draw3DFrame(poseStack,buffer,splitFace,r,g,b,1.0f);

            poseStack.popPose();
        }
        event.setCanceled(validSplitLocationHighlighted);
    }



    public static boolean splitHovered()
    {
        return validSplitLocationHighlighted;
    }

    public static BlockPos splitPos()
    {
        return lastHighlightedTarget;
    }

    public static Direction splitDirection()
    {
        return lastHighlightedSplitFace;
    }

    public static boolean existingSplitHighlighted(Level playerLevel)
    {
        if (validSplitLocationHighlighted)
        {
            Split split = Split.from(lastHighlightedTarget,lastHighlightedSplitFace);

            return ChunkSplits.levelHasSplit(playerLevel,split);
        }
        return false;
    }

    private static Direction getClosestFace(BlockHitResult hit)
    {
        Direction hitFace = hit.getDirection();
        Vec3 hitVec = hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos()));

        double x = hitVec.x;
        double y = hitVec.y;
        double z = hitVec.z;

        double threshold = 0.25;

        double closestX = Math.min(x, 1.0 - x);
        double closestY = Math.min(y, 1.0 - y);
        double closestZ = Math.min(z, 1.0 - z);

        Direction.Axis axis = hitFace.getAxis();

        if (axis == Direction.Axis.Y) {
            if (Math.min(closestX, closestZ) > threshold)
            {
                return hitFace;
            }
            if (closestX < closestZ)
            {
                return (x < 0.5) ? Direction.WEST : Direction.EAST;
            }
            else
            {
                return (z < 0.5) ? Direction.NORTH : Direction.SOUTH;
            }
        }
        else if (axis == Direction.Axis.X)
        {
            if (Math.min(closestY, closestZ) > threshold)
            {
                return hitFace;
            }
            if (closestY < closestZ)
            {
                return (y < 0.5) ? Direction.DOWN : Direction.UP;
            }
            else
            {
                return (z < 0.5) ? Direction.NORTH : Direction.SOUTH;
            }
        }
        else
        {
            if (Math.min(closestX, closestY) > threshold)
            {
                return hitFace;
            }
            if (closestX < closestY)
            {
                return (x < 0.5) ? Direction.WEST : Direction.EAST;
            }
            else
            {
                return (y < 0.5) ? Direction.DOWN : Direction.UP;
            }
        }
    }

    private static void draw3DFrame(PoseStack pose, VertexConsumer buffer, Direction face,
                                   float r, float g, float b, float a)
    {
        float start = -P;
        float end = 1.0f + P;
        float delta = 0.001f;

        pose.pushPose();

        alignToFace(pose,face);

        pose.translate(0,0.001f,0);

        drawSolidBox(pose, buffer, start, -delta, start, end, P, -delta, r, g, b, a);
        drawSolidBox(pose, buffer, start, -delta, 1.0f+delta, end, P, end, r, g, b, a);
        drawSolidBox(pose, buffer, start, -delta, -delta, -delta, P, 1.0f+delta, r, g, b, a);
        drawSolidBox(pose, buffer, 1.0f+delta, -delta, -delta, end, P, 1.0f+delta, r, g, b, a);

        PoseStack.Pose p = pose.last();

        Vector3f pos = new Vector3f(0,0,0);
        p.pose().getTranslation(pos);

        pose.popPose();
    }

    private static void alignToFace(PoseStack pose, Direction face)
    {
        pose.translate(0.5f,0.5f,0.5f);
        switch (face) {
            case DOWN  -> pose.mulPose(Axis.XP.rotationDegrees(180));
            case NORTH -> pose.mulPose(Axis.XP.rotationDegrees(-90));
            case SOUTH -> pose.mulPose(Axis.XP.rotationDegrees(90));
            case WEST  -> pose.mulPose(Axis.ZP.rotationDegrees(90));
            case EAST  -> pose.mulPose(Axis.ZP.rotationDegrees(-90));
            case UP    -> {}
        }
        pose.translate(-0.5f, 0.5f - P / 2.0f, -0.5f);
    }

    private static void drawSolidBox(PoseStack pose, VertexConsumer buffer,
                                     float minX, float minY, float minZ,
                                     float maxX, float maxY, float maxZ,
                                     float r, float g, float b, float a)
    {
        Matrix4f matrix = pose.last().pose();

        renderQuad(matrix, buffer, minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ, r, g, b, a);
        renderQuad(matrix, buffer, minX, maxY, minZ, minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, r, g, b, a);
        renderQuad(matrix, buffer, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ, maxX, minY, minZ, r, g, b, a);
        renderQuad(matrix, buffer, minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, r, g, b, a);
        renderQuad(matrix, buffer, minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, r, g, b, a);
        renderQuad(matrix, buffer, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, maxX, minY, maxZ, r, g, b, a);
    }

    private static void renderQuad(Matrix4f matrix, VertexConsumer buffer,
                                   float x1, float y1, float z1,
                                   float x2, float y2, float z2,
                                   float x3, float y3, float z3,
                                   float x4, float y4, float z4,
                                   float r, float g, float b, float a) {

        addV(buffer, matrix, x1, y1, z1, r, g, b, a);
        addV(buffer, matrix, x2, y2, z2, r, g, b, a);
        addV(buffer, matrix, x3, y3, z3, r, g, b, a);
        addV(buffer, matrix, x4, y4, z4, r, g, b, a);
    }

    private static void addV(VertexConsumer buffer, Matrix4f matrix, float x, float y, float z,
                             float r, float g, float b, float a) {
        buffer.addVertex(matrix, x, y, z)
            .setColor(r, g, b, a)
            .setUv(0, 0)
            .setUv2(15,15)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setNormal(0, 1, 0);
    }


}
