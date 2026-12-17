package com.jayy.world_splitter.client;

import static net.minecraft.core.Direction.AxisDirection.POSITIVE;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.jayy.world_splitter.connectivity.Connectivity;
import com.jayy.world_splitter.index.WSItems;
import com.jayy.world_splitter.split.ChunkSplits;
import com.jayy.world_splitter.split.Split;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

public class SplitHighlightRenderer
{
    private static final float T = 0.25f; // threshold for how far away from the edge to count as a highlight
    private static Direction lastHighlightedSplitFace = null;
    private static BlockPos lastHighlightedTarget = null;
    private static boolean validSplitLocationHighlighted = false;

    private static final float[][] LINE_POSITIONS = {
        {0,0,0},
        {T,0,T},
        {1-T,0,T},
        {1,0,0},
        {0,0,0},
        {0,0,1},
        {1,0,1},
        {1-T,0,1-T},
        {T,0,1-T},
        {0,0,1},
        {T,0,1-T},
        {T,0,T},
        {1-T,0,T},
        {1-T,0,1-T},
        {1,0,1},
        {1,0,0},
    };

    private static final float[][] SIDE_POSITIONS = {
        {1,0,0},
        {1-T,0,T},
        {1-T,0,1-T},
        {1,0,1},
    };

    private static final float[][] CENTER_POSITIONS = {
        {T,0,T},
        {1-T,0,T},
        {1-T,0,1-T},
        {T,0,1-T},
    };

    public static void onRenderBlockHighlight(RenderHighlightEvent.Block event)
    {
        Player player = Minecraft.getInstance().player;
        if (player == null || !player.getMainHandItem().is(WSItems.SPLITTING_AXE.get()))
        {
            return;
        }

        BlockHitResult hit = event.getTarget();
        BlockPos pos = hit.getBlockPos();
        PoseStack poseStack = event.getPoseStack();
        Vec3 cameraPos = event.getCamera().getPosition();

        Direction splitFace = getClosestFace(hit);
        Direction hitFace = hit.getDirection();

        if (splitFace == hitFace) // don't split on front face
        {
            validSplitLocationHighlighted = false;
        }
        else if (lastHighlightedSplitFace != splitFace || lastHighlightedTarget != pos)
        {
            lastHighlightedTarget = pos;
            lastHighlightedSplitFace = splitFace;
            validSplitLocationHighlighted = Connectivity.areAdjacentHitboxesTouchingForSplit(event.getCamera().getEntity().level(),pos,splitFace);
        }
        

        poseStack.pushPose();
        
        double x = pos.getX() - cameraPos.x;
        double y = pos.getY() - cameraPos.y;
        double z = pos.getZ() - cameraPos.z;
        poseStack.translate(x,y,z);

        float hitOffset = (float)hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos())).get(hitFace.getAxis());

        float offset = hitFace.getAxisDirection()==POSITIVE ? 1.0f-hitOffset : hitOffset;

        if (splitFace == hitFace || splitFace == hitFace.getOpposite())
        {
            alignToFace(poseStack, hitFace,offset);
        }
        else
        {
            alignToFaceAndDir(poseStack, hitFace, splitFace,offset);
        }
        poseStack.translate(0,0.0011f, 0);
        

        boolean existingHighlighted = existingSplitHighlighted(event.getCamera().getEntity().level());
        
        VertexConsumer quadBuffer = event.getMultiBufferSource().getBuffer(RenderType.debugQuads());

        float r,g,b,a;

        a = 0.75f;

        if (existingHighlighted)
        {
            r = 0.1f;
            g = 0.1f;
            b = 0.1f;
            a = 0.75f;
        }
        else if (validSplitLocationHighlighted)
        {
            r = 1.0f;
            g = 0.1f;
            b = 0.1f;
            a = 0.75f;
        }
        else
        {
            r = 0.9f;
            g = 0.9f;
            b = 0.9f;
            a = 0.5f;
        }

        if (splitFace == hitFace.getOpposite())
        {
            drawHighlight(poseStack, quadBuffer, CENTER_POSITIONS, r, g, b, a);
        }
        else if (splitFace != hitFace)
        {
            drawHighlight(poseStack, quadBuffer, SIDE_POSITIONS, r, g, b, a);
        }


        VertexConsumer lineBuffer = event.getMultiBufferSource().getBuffer(RenderType.lineStrip());
        drawHighlight(poseStack, lineBuffer, LINE_POSITIONS, 0.9f, 0.9f, 0.9f, 1);

        poseStack.popPose();


        event.setCanceled(true);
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
                return hitFace.getOpposite();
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
                return hitFace.getOpposite();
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
                return hitFace.getOpposite();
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

    private static void drawHighlight(PoseStack pose, VertexConsumer buffer, float[][] positions, float r, float g, float b, float a)
    {
        Pose p = pose.last();

        for (float[] pos : positions)
        {
            addV(buffer,p,pos[0],pos[1],pos[2],r,g,b,a);
        }
    }

    private static void alignToFace(PoseStack pose, Direction face, float offset)
    {
        pose.translate(0.5f,0.5f,0.5f);
        pose.mulPose(face.getRotation());
        pose.translate(-0.5f, 0.5f, -0.5f);
        pose.translate(0, -offset, 0);
    }

    private static void alignToFaceAndDir(PoseStack pose, Direction face,Direction dir, float offset)
    {
        pose.translate(0.5f,0.5f,0.5f);

        Vector3f a1 = new Vector3f(face.getStepX(),face.getStepY(),face.getStepZ());
        Vector3f a2 = new Vector3f(dir.getStepX(),dir.getStepY(),dir.getStepZ());

        Vector3f b1 = new Vector3f(0,1,0);
        Vector3f b2 = new Vector3f(1,0,0);

        Matrix3f A = basis(a1, a2);
        Matrix3f B = basis(b1, b2);

        Matrix3f R = A.mul(B.transpose(new Matrix3f()), new Matrix3f());

        pose.mulPose(R.getNormalizedRotation(new Quaternionf()));

        pose.translate(-0.5f, 0.5f, -0.5f);
        pose.translate(0, -offset, 0);
    }

    private static Matrix3f basis(Vector3f u, Vector3f v)
    {
        Vector3f x = new Vector3f(u).normalize();
        Vector3f z = x.cross(v, new Vector3f()).normalize();
        Vector3f y = z.cross(x, new Vector3f());
        return new Matrix3f().setColumn(0, x).setColumn(1, y).setColumn(2, z);
    }


    private static void addV(VertexConsumer buffer, Pose p, float x, float y, float z,
                             float r, float g, float b, float a)
    {
        buffer.addVertex(p, x, y, z)
            .setColor(r, g, b, a)
            .setNormal(0, 1, 0);
    }


}
