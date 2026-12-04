package net.earthcomputer.clientcommands.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer;
import net.minecraft.client.renderer.feature.submit.TranslucentSubmit;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class RenderQueueFeatureRendererRegular extends RenderTypeFeatureRenderer<RenderQueueFeatureRendererRegular.Submit> {
    public static final FeatureRendererType<Submit> TYPE = FeatureRendererType.create("clientcommands Render Queue Regular");

    @Override
    protected void buildGroup(FeatureFrameContext context, List<Submit> submits) {
        VertexConsumer builder = this.getVertexBuilder(RenderTypes.lines());
        for (Submit submit : submits) {
            submit.state().draw(submit.pose(), builder);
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
