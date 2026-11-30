package com.mofengbaizhi.tinkersnewlife.client.renderer;

import com.mofengbaizhi.tinkersnewlife.content.entity.DreadsteelSlashEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class DreadsteelSlashRenderer extends EntityRenderer<DreadsteelSlashEntity> {
    private static final ResourceLocation CORE = new ResourceLocation("tinkersnewlife", "textures/entity/dreadsteel_oracle_spark.png");
    private static final ResourceLocation TRAIL = new ResourceLocation("tinkersnewlife", "textures/entity/dreadsteel_oracle_aurora_trail.png");

    public DreadsteelSlashRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override public ResourceLocation getTextureLocation(DreadsteelSlashEntity entity) { return CORE; }

    @Override public void render(DreadsteelSlashEntity entity, float yaw, float partial, PoseStack pose,
            MultiBufferSource buffers, int light) {
        float fade = Mth.clamp(1f - (entity.trailAge() + partial) / (float)DreadsteelSlashEntity.SWING_LIFETIME, 0f, 1f);
        pose.pushPose();
        try {
            float spin = entity.trailRoll() + (entity.isSwingSlash() ? (entity.tickCount + partial) * 57f : 0f);
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(spin));
            float scale = entity.isSwingSlash() ? .16f : .28f;
            pose.scale(scale, scale, scale);
            Minecraft.getInstance().getTextureManager().bindForSetup(CORE);
            VertexConsumer v = buffers.getBuffer(RenderType.entityTranslucentEmissive(CORE));
            Matrix4f m = pose.last().pose();
            float baseHalf = entity.trailWidth() * .12f;
            crescent(v, m, baseHalf, entity.trailRoll(), fade);
            quad(v,m,-.16f,-.78f,.16f,.78f,fade*.4f);
            // Three offset hot edges add depth around the luminous blade core.
            for(int i=0;i<3;i++) {
                float o=(i-1)*.11f, a=fade*(.25f+i*.12f);
                quad(v,m,-.86f+o,-.86f,.86f+o,.86f,a);
            }
            var trail = buffers.getBuffer(RenderType.entityTranslucentEmissive(TRAIL));
            trail(entity,partial,pose,trail,fade);
        } finally { pose.popPose(); }
        super.render(entity,yaw,partial,pose,buffers,light);
    }

    private static void crescent(VertexConsumer v, Matrix4f m, float radius, float roll, float fade) {
        var pose = new PoseStack();
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(roll));
        Matrix4f r = pose.last().pose();
        for (int i=0;i<22;i++) {
            double a0 = Math.toRadians(-66 + i * 6.0), a1 = a0 + Math.toRadians(6);
            float t0=i/22f,t1=(i+1)/22f;
            float taper0=(float)Math.pow(Math.sin(Math.PI*t0),.52), taper1=(float)Math.pow(Math.sin(Math.PI*t1),.52);
            float w0=radius*(.08f+.42f*taper0), w1=radius*(.08f+.42f*taper1);
            float x0=(float)Math.cos(a0)*radius,z0=(float)Math.sin(a0)*radius;
            float x1=(float)Math.cos(a1)*radius,z1=(float)Math.sin(a1)*radius;
            bladeVertex(v,m,r,x0-w0,z0,75,8,119,(int)(fade*255));
            bladeVertex(v,m,r,x1-w1,z1,101,22,169,(int)(fade*245));
            bladeVertex(v,m,r,x1+w1,z1,240,178,255,(int)(fade*210));
            bladeVertex(v,m,r,x0+w0,z0,255,239,255,(int)(fade*225));
        }
    }
    private static void bladeVertex(VertexConsumer v, Matrix4f m, Matrix4f r, float x,float z,int red,int green,int blue,int alpha) {
        var p=r.transformPosition(new org.joml.Vector3f(x,0,z));
        v.vertex(m,p.x,p.y,p.z).color(red,green,blue,alpha).uv(.5f+x*.4f,.5f-z*.4f)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(0,1,0).endVertex();
    }
    private static void quad(VertexConsumer v,Matrix4f m,float l,float t,float r,float b,float a){
        float alpha=Mth.clamp(a,0,1);
        v.vertex(m,l,b,0).color(255,184,255,(int)(255*alpha)).uv(0,1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(0,0,1).endVertex();
        v.vertex(m,r,b,0).color(255,184,255,(int)(255*alpha)).uv(1,1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(0,0,1).endVertex();
        v.vertex(m,r,t,0).color(255,246,255,(int)(255*alpha)).uv(1,0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(0,0,1).endVertex();
        v.vertex(m,l,t,0).color(255,246,255,(int)(255*alpha)).uv(0,0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(0,0,1).endVertex();
    }
    private static void trail(DreadsteelSlashEntity e,float partial,PoseStack pose,VertexConsumer v,float fade){
        var points=e.trailPoints(partial);if(points.size()<3)return;Matrix4f m=pose.last().pose();
        Vec3 dir=e.getDeltaMovement().normalize();Vec3 side=new Vec3(0,1,0).cross(dir).normalize();if(side.lengthSqr()<1e-5)side=new Vec3(1,0,0);
        for(int i=0;i<points.size()-1;i++){
            float t=i/(float)(points.size()-1), a=fade*(1-t)*.72f,w=.045f*(1-t)+.004f;
            Vec3 p=points.get(i).subtract(e.getPosition(partial)),q=points.get(i+1).subtract(e.getPosition(partial));
            Vec3 ps=p.add(side.scale(w)),ms=p.subtract(side.scale(w)),qs=q.add(side.scale(w*.7)),mq=q.subtract(side.scale(w*.7));
            emit(v,m,ps,255,200,255,(int)(255*a));emit(v,m,qs,225,90,255,(int)(255*a*.45));
            emit(v,m,mq,220,90,255,(int)(255*a*.45));emit(v,m,ms,255,200,255,(int)(255*a));
        }
    }
    private static void emit(VertexConsumer v,Matrix4f m,Vec3 p,int r,int g,int b,int a){
        v.vertex(m,(float)p.x,(float)p.y,(float)p.z).color(r,g,b,a).uv(0,0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(15728880).normal(0,1,0).endVertex();
    }
}