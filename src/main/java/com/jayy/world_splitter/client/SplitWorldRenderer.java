package com.jayy.world_splitter.client;

import com.jayy.world_splitter.index.Attachments;
import com.jayy.world_splitter.split.Split;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class SplitWorldRenderer
{
    // I want to change this later on to render an actual texture instead of just a black box
    // Want something that has some transparency and fades away further from the split


    private static final float P = 0.0625f; // size of 1 pixel
    public static void onRenderLevelStage(RenderLevelStageEvent event)
    {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES)
        {
            return;
        }

        PoseStack pose = event.getPoseStack();
        VertexConsumer buffer = Minecraft.getInstance()
            .renderBuffers().bufferSource().getBuffer(RenderType.debugQuads());
        Level level = Minecraft.getInstance().level;

        BlockPos playerPos = Minecraft.getInstance().player.blockPosition();
        int playerChunkX = playerPos.getX() >> 4;
        int playerChunkZ = playerPos.getZ() >> 4;

        // render splits within 8 chunks
        for (int cx = -8; cx <= 8; cx++)
        {
            for (int cz = -8; cz <= 8; cz++)
            {
                ChunkAccess chunk = level.getChunkSource().getChunkNow(playerChunkX + cx, playerChunkZ + cz);

                if (chunk == null)
                {
                    continue;
                }

                Long2ByteOpenHashMap map = chunk.getData(Attachments.SPLIT_MAP_ATTACHMENT.get());

                BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos();

                map.forEach((pos,bitmask) -> {
                    mutablePos.set(pos);
                    for (Direction.Axis axis : Direction.Axis.values())
                    {
                        if (Split.containsAxis(bitmask,axis))
                        {
                            drawSplit(pose,buffer,mutablePos,axis,level,event.getCamera());
                        }
                    }
                });
            }
        }
    }

    private static void drawSplit(PoseStack pose, VertexConsumer buffer, BlockPos pos, Direction.Axis axis,
                                  Level level, Camera camera)
    {
        BlockPos pos1 = pos;
        Direction dir = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        BlockPos pos2 = pos1.relative(dir);

        // draw for both blocks
        drawBlockEdgeRing(pose, buffer, level, pos1, dir, camera);
        drawBlockEdgeRing(pose, buffer, level, pos2, dir.getOpposite(), camera);
    }

    private static void drawBlockEdgeRing(PoseStack pose, VertexConsumer buffer, Level level, BlockPos pos,
                                          Direction splitSide, Camera camera)
    {
        BlockState state = level.getBlockState(pos);
        VoxelShape shape = state.getShape(level, pos);
        if (shape.isEmpty())
        {
            return;
        }

        pose.pushPose();
        pose.translate(
            pos.getX() - camera.getPosition().x,
            pos.getY() - camera.getPosition().y,
            pos.getZ() - camera.getPosition().z
        );

        Matrix4f matrix = pose.last().pose();
        float t = 2.0f * P; // Thickness
        float o = 0.001f; // Z-fight offset

        for (AABB box : shape.toAabbs())
        {
            renderRing(matrix, buffer, box, splitSide, t, o);
        }

        pose.popPose();
    }

    private static void renderRing(Matrix4f matrix, VertexConsumer buffer, AABB box, Direction side, float length, float o) {
        float minX = (float)box.minX - o, maxX = (float)box.maxX + o;
        float minY = (float)box.minY - o, maxY = (float)box.maxY + o;
        float minZ = (float)box.minZ - o, maxZ = (float)box.maxZ + o;

        Direction dir = side.getOpposite();

        switch (side) {
            case UP -> {
                if (box.maxY < 0.9) return;
                float y = (float)box.maxY;
                drawEdge(matrix, buffer, new Vector3f(minX, y, (float)box.minZ - o), new Vector3f(maxX, y, (float)box.minZ - o), dir, length);
                drawEdge(matrix, buffer, new Vector3f(minX, y, (float)box.maxZ + o), new Vector3f(maxX, y, (float)box.maxZ + o), dir, length);
                drawEdge(matrix, buffer, new Vector3f((float)box.minX - o, y, minZ), new Vector3f((float)box.minX - o, y, maxZ), dir, length);
                drawEdge(matrix, buffer, new Vector3f((float)box.maxX + o, y, minZ), new Vector3f((float)box.maxX + o, y, maxZ), dir, length);
            }
            case DOWN -> {
                if (box.minY > 0.1) return;
                float y = (float)box.minY;
                drawEdge(matrix, buffer, new Vector3f(minX, y, (float)box.minZ - o), new Vector3f(maxX, y, (float)box.minZ - o), dir, length);
                drawEdge(matrix, buffer, new Vector3f(minX, y, (float)box.maxZ + o), new Vector3f(maxX, y, (float)box.maxZ + o), dir, length);
                drawEdge(matrix, buffer, new Vector3f((float)box.minX - o, y, minZ), new Vector3f((float)box.minX - o, y, maxZ), dir, length);
                drawEdge(matrix, buffer, new Vector3f((float)box.maxX + o, y, minZ), new Vector3f((float)box.maxX + o, y, maxZ), dir, length);
            }
            case NORTH -> {
                if (box.minZ > 0.1) return;
                float z = (float)box.minZ;
                drawEdge(matrix, buffer, new Vector3f(minX, (float)box.maxY + o, z), new Vector3f(maxX, (float)box.maxY + o, z), dir, length);
                drawEdge(matrix, buffer, new Vector3f(minX, (float)box.minY - o, z), new Vector3f(maxX, (float)box.minY - o, z), dir, length);
                drawEdge(matrix, buffer, new Vector3f((float)box.minX - o, minY, z), new Vector3f((float)box.minX - o, maxY, z), dir, length);
                drawEdge(matrix, buffer, new Vector3f((float)box.maxX + o, minY, z), new Vector3f((float)box.maxX + o, maxY, z), dir, length);
            }
            case SOUTH -> {
                if (box.maxZ < 0.9) return;
                float z = (float)box.maxZ;
                drawEdge(matrix, buffer, new Vector3f(minX, (float)box.maxY + o, z), new Vector3f(maxX, (float)box.maxY + o, z), dir, length);
                drawEdge(matrix, buffer, new Vector3f(minX, (float)box.minY - o, z), new Vector3f(maxX, (float)box.minY - o, z), dir, length);
                drawEdge(matrix, buffer, new Vector3f((float)box.minX - o, minY, z), new Vector3f((float)box.minX - o, maxY, z), dir, length);
                drawEdge(matrix, buffer, new Vector3f((float)box.maxX + o, minY, z), new Vector3f((float)box.maxX + o, maxY, z), dir, length);
            }
            case WEST -> {
                if (box.minX > 0.1) return;
                float x = (float)box.minX;
                drawEdge(matrix, buffer, new Vector3f(x, (float)box.maxY + o, minZ), new Vector3f(x, (float)box.maxY + o, maxZ), dir, length);
                drawEdge(matrix, buffer, new Vector3f(x, (float)box.minY - o, minZ), new Vector3f(x, (float)box.minY - o, maxZ), dir, length);
                drawEdge(matrix, buffer, new Vector3f(x, minY, (float)box.minZ - o), new Vector3f(x, maxY, (float)box.minZ - o), dir, length);
                drawEdge(matrix, buffer, new Vector3f(x, minY, (float)box.maxZ + o), new Vector3f(x, maxY, (float)box.maxZ + o), dir, length);
            }
            case EAST -> {
                if (box.maxX < 0.9) return;
                float x = (float)box.maxX;
                drawEdge(matrix, buffer, new Vector3f(x, (float)box.maxY + o, minZ), new Vector3f(x, (float)box.maxY + o, maxZ), dir, length);
                drawEdge(matrix, buffer, new Vector3f(x, (float)box.minY - o, minZ), new Vector3f(x, (float)box.minY - o, maxZ), dir, length);
                drawEdge(matrix, buffer, new Vector3f(x, minY, (float)box.minZ - o), new Vector3f(x, maxY, (float)box.minZ - o), dir, length);
                drawEdge(matrix, buffer, new Vector3f(x, minY, (float)box.maxZ + o), new Vector3f(x, maxY, (float)box.maxZ + o), dir, length);
            }
        }
    }
    private static void drawEdge(Matrix4f matrix, VertexConsumer buffer, Vector3f p1, Vector3f p2, Direction normalDir, float length) {
        float x3 = p2.x() + (normalDir.getStepX() * length);
        float y3 = p2.y() + (normalDir.getStepY() * length);
        float z3 = p2.z() + (normalDir.getStepZ() * length);

        float x4 = p1.x() + (normalDir.getStepX() * length);
        float y4 = p1.y() + (normalDir.getStepY() * length);
        float z4 = p1.z() + (normalDir.getStepZ() * length);

        buffer.addVertex(matrix, p1.x(), p1.y(), p1.z()).setColor(0,0,0,255);
        buffer.addVertex(matrix, p2.x(), p2.y(), p2.z()).setColor(0,0,0,255);
        buffer.addVertex(matrix, x3, y3, z3).setColor(0,0,0,255);
        buffer.addVertex(matrix, x4, y4, z4).setColor(0,0,0,255);
    }
}