package net.earthcomputer.clientcommands.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.feature.submit.TranslucentSubmit;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.util.List;

public final class RenderQueueFeatureRendererNoFog extends RenderTypeFeatureRenderer<RenderQueueFeatureRendererNoFog.Submit> {
    public static final FeatureRendererType<Submit> TYPE = FeatureRendererType.create("clientcommands Render Queue No Fog");

    // all zero, so FogColor.a = 0 and apply_fog leaves the color unchanged
    private @Nullable GpuBuffer noFogBuffer;

    @Override
    protected void buildGroup(FeatureFrameContext context, List<Submit> submits) {
        VertexConsumer builder = this.getVertexBuilder(RenderTypes.lines());
        for (Submit submit : submits) {
            submit.state().draw(submit.pose(), builder);
        }
    }

    @Override
    public void executeGroup(FeatureFrameContext context, @Nullable OitStage stage, RenderPass renderPass, int groupIndex, List<Submit> submits, boolean strictlyOrdered) {
        if (this.noFogBuffer == null) {
            this.noFogBuffer = RenderSystem.getDevice().createBuffer(() -> "clientcommands no fog", GpuBuffer.USAGE_UNIFORM, ByteBuffer.allocateDirect(FogRenderer.FOG_UBO_SIZE));
        }
        // the fog uniform is bound from this global for every draw, so swap it out while drawing the shapes
        GpuBufferSlice previousFog = RenderSystem.getShaderFog();
        RenderSystem.setShaderFog(this.noFogBuffer.slice());
        try {
            super.executeGroup(context, stage, renderPass, groupIndex, submits, strictlyOrdered);
        } finally {
            if (previousFog != null) {
                RenderSystem.setShaderFog(previousFog);
            }
        }
    }

    @Override
    public void close() {
        if (this.noFogBuffer != null) {
            this.noFogBuffer.close();
            this.noFogBuffer = null;
        }
    }

    public record Submit(PoseStack.Pose pose, Shape.RenderState state) implements TranslucentSubmit {
        @Override
        public float distanceToCameraSq() {
            Vec3 center = this.state.center();
            return TranslucentSubmit.computeDistanceToCameraSq(this.pose.pose(), (float) center.x(), (float) center.y(), (float) center.z());
        }

        @Override
        public FeatureRendererType<Submit> featureType() {
            return TYPE;
        }
    }
}
