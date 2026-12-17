package com.jayy.world_splitter.client;

import static net.minecraft.core.Direction.AxisDirection.NEGATIVE;
import static net.minecraft.core.Direction.AxisDirection.POSITIVE;

import java.util.Collection;

import org.joml.Quaterniondc;
import org.joml.Quaternionf;
import org.joml.Vector3dc;
import org.joml.Vector3f;

import com.jayy.world_splitter.index.WSAttachments;
import com.jayy.world_splitter.split.Split;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;

import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.SableCompanion;
import dev.ryanhcode.sable.companion.SubLevelAccess;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public class SplitWorldRenderer
{
    public static final RenderType SPLIT_RENDERER = RenderType.create(
        "split_renderer",
        DefaultVertexFormat.POSITION_COLOR,
        VertexFormat.Mode.QUADS,
        1536,
        true,
        true,
        RenderType.CompositeState.builder()
            .setShaderState(RenderType.POSITION_COLOR_SHADER)
            .setLayeringState(RenderType.VIEW_OFFSET_Z_LAYERING)
            .setTransparencyState(RenderType.TRANSLUCENT_TRANSPARENCY)
            .setWriteMaskState(RenderType.COLOR_WRITE)
            .setCullState(RenderType.NO_CULL)
            .setOutputState(RenderType.TRANSLUCENT_TARGET)
            .createCompositeState(false)
    );

    private static final float P = 0.0625f; // size of 1 pixel
    public static void onRenderLevelStage(RenderLevelStageEvent event)
    {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_WEATHER)
        {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        VertexConsumer buffer = Minecraft.getInstance()
            .renderBuffers().bufferSource().getBuffer(SPLIT_RENDERER);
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

                Long2ByteOpenHashMap map = chunk.getData(WSAttachments.SPLIT_MAP_ATTACHMENT.get());

                map.forEach((pos,bitmask) -> {
                    for (Direction.Axis axis : Direction.Axis.values())
                    {
                        if (Split.containsAxis(bitmask,axis))
                        {
                            poseStack.pushPose();
                            setPose(poseStack, BlockPos.of(pos), event.getCamera());
                            drawSplit(poseStack,buffer,BlockPos.of(pos),axis,level);
                            poseStack.popPose();
                        }
                    }
                });
            }
        }

        // render splits for sublevels within 8 chunks = 128 blocks
        int r = 128;
        Iterable<? extends SubLevelAccess> sublevels = SableCompanion.INSTANCE.getAllIntersecting(level, new BoundingBox3d(
            playerPos.getX()-r, playerPos.getY()-r, playerPos.getZ()-r, 
            playerPos.getX()+r, playerPos.getY()+r, playerPos.getZ()+r));

        SubLevelContainer container = ClientSubLevelContainer.getContainer(level);
        
        for (SubLevelAccess access : sublevels)
        {
            ClientSubLevel sublevel = (ClientSubLevel)container.getSubLevel(access.getUniqueId());

            Collection<PlotChunkHolder> chunks = sublevel.getPlot().getLoadedChunks();
            
            for (PlotChunkHolder holder : chunks)
            {
                LevelChunk chunk = holder.getChunk();

                Long2ByteOpenHashMap map = chunk.getData(WSAttachments.SPLIT_MAP_ATTACHMENT.get());

                map.forEach((pos,bitmask) -> {
                    for (Direction.Axis axis : Direction.Axis.values())
                    {
                        if (Split.containsAxis(bitmask,axis))
                        {
                            poseStack.pushPose();
                            setPoseSublevel(poseStack, BlockPos.of(pos), event.getCamera(), sublevel.renderPose());
                            drawSplit(poseStack,buffer,BlockPos.of(pos),axis,level);
                            poseStack.popPose();
                        }
                    }
                });
            }

        }
    }

    private static void setPose(PoseStack poseStack, BlockPos pos, Camera camera)
    {
        poseStack.translate(
            pos.getX() - camera.getPosition().x,
            pos.getY() - camera.getPosition().y,
            pos.getZ() - camera.getPosition().z
        );
    }

    private static void setPoseSublevel(PoseStack poseStack, BlockPos pos, Camera camera, Pose3dc renderPose)
    {
            Vector3dc position = renderPose.position();
            Vector3dc rotationPoint = renderPose.rotationPoint();
            Quaterniondc orientation = renderPose.orientation();
            Vector3dc scale = renderPose.scale();

            Vec3 camPos = camera.getPosition();


            poseStack.translate(
                    (float) (position.x() - camPos.x),
                    (float) (position.y() - camPos.y),
                    (float) (position.z() - camPos.z)
            );
            poseStack.mulPose(new Quaternionf(orientation));
            poseStack.translate(
                (float) -(rotationPoint.x() - pos.getX()),
                (float) -(rotationPoint.y() - pos.getY()),
                (float) -(rotationPoint.z() - pos.getZ())
            );
            poseStack.scale((float) scale.x(), (float) scale.y(), (float) scale.z());
    }

    private static void drawSplit(PoseStack pose, VertexConsumer buffer, BlockPos pos, Direction.Axis axis,Level level)
    {
        BlockPos pos1 = pos;
        Direction dir = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        BlockPos pos2 = pos1.relative(dir);

        // draw for both blocks
        drawBlockEdgeRing(pose, buffer, level, pos1, dir);
        pose.pushPose();
        pose.translate(dir.getStepX(), dir.getStepY(), dir.getStepZ());
        drawBlockEdgeRing(pose, buffer, level, pos2, dir.getOpposite());
        pose.popPose();
    }

    private static void drawBlockEdgeRing(PoseStack pose, VertexConsumer buffer, Level level, BlockPos pos, Direction splitSide)
    {
        BlockState state = level.getBlockState(pos);
        VoxelShape shape = state.getShape(level, pos);
        if (shape.isEmpty())
        {
            return;
        }


        Pose p = pose.last();
        float t = 2.0f * P; // Max thickness
        float o = 0.001f; // Z-fight offset

        for (AABB box : shape.toAabbs())
        {
            // use different offset for each direction to prevent fighting
            renderRing(p, buffer, box, splitSide, t, o + splitSide.get3DDataValue() * o * 0.01f);
        }
    }

    private static void renderRing(Pose p, VertexConsumer buffer, AABB box, Direction side, float maxLength, float o)
    {
        Vector3f min = convert(box.getMinPosition().subtract(o,o,o));
        Vector3f max = convert(box.getMaxPosition().add(o,o,o));
        
        Axis axis = side.getAxis();

        int a1 = axis.ordinal();
        int a2 = (a1 + 1) % 3;
        int a3 = (a1 + 2) % 3;

        if ((side.getAxisDirection() == POSITIVE && max.get(a1) < 0.9) || 
            (side.getAxisDirection() == NEGATIVE && min.get(a1) > 0.1))
        {
            return;
        }

        float axisEdge = side.getAxisDirection() == POSITIVE ? 1.0f : 0.0f;
        Vector3f axisVec = new Vector3f().setComponent(a1, axisEdge);

        Vector3f p1 = new Vector3f(axisVec).setComponent(a2, min.get(a2)).setComponent(a3, min.get(a3));
        Vector3f p2 = new Vector3f(axisVec).setComponent(a2, max.get(a2)).setComponent(a3, min.get(a3));
        Vector3f p3 = new Vector3f(axisVec).setComponent(a2, max.get(a2)).setComponent(a3, max.get(a3));
        Vector3f p4 = new Vector3f(axisVec).setComponent(a2, min.get(a2)).setComponent(a3, max.get(a3));

        Direction opp = side.getOpposite();

        float length = Math.min(maxLength,(float)(max.get(a1)-min.get(a1)));

        drawEdge(p, buffer, p1, p2, opp, length);
        drawEdge(p, buffer, p2, p3, opp, length);
        drawEdge(p, buffer, p3, p4, opp, length);
        drawEdge(p, buffer, p4, p1, opp, length);
        drawFace(p, buffer, p1, p2, p3, p4);
    }


    private static void drawEdge(Pose p, VertexConsumer buffer, Vector3f p1, Vector3f p2, Direction edgeDir, float length)
    {
        Vector3f p3 = new Vector3f(p2).add(edgeDir.step().mul(length));
        Vector3f p4 = new Vector3f(p1).add(edgeDir.step().mul(length));

        addV(p,buffer,p1,0.0f,0.0f,0.0f,1.0f);
        addV(p,buffer,p2,0.0f,0.0f,0.0f,1.0f);
        addV(p,buffer,p3,0.0f,0.0f,0.0f,0.0f);
        addV(p,buffer,p4,0.0f,0.0f,0.0f,0.0f);
    }

    private static void drawFace(Pose p, VertexConsumer buffer, Vector3f p1, Vector3f p2, Vector3f p3, Vector3f p4)
    {
        addV(p,buffer,p1,0.0f,0.0f,0.0f,1.0f);
        addV(p,buffer,p2,0.0f,0.0f,0.0f,1.0f);
        addV(p,buffer,p3,0.0f,0.0f,0.0f,1.0f);
        addV(p,buffer,p4,0.0f,0.0f,0.0f,1.0f);
    }

    private static void addV(Pose p, VertexConsumer buffer, Vector3f pos, float r, float g, float b, float a)
    {
        buffer.addVertex(p,pos)
            .setColor(r,g,b,a)
            .setUv(15, 15)
            .setUv2(15, 15)
            .setNormal(0,1,0);
    }

    private static Vector3f convert(Vec3 v)
    {
        return new Vector3f((float)v.x,(float)v.y,(float)v.z);
    }
}