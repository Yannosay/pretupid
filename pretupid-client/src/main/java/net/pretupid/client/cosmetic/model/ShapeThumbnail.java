package net.pretupid.client.cosmetic.model;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class ShapeThumbnail {
	private static final int SAMPLES = 2;
	private static final float DEGREES = (float) (Math.PI / 180.0);
	private static final float PITCH = 20f * DEGREES;
	private static final float MARGIN = 0.05f;
	private static final int[][] FACES = {
		{5, 4, 0, 1},
		{2, 3, 7, 6},
		{0, 4, 7, 3},
		{1, 0, 3, 2},
		{5, 1, 2, 6},
		{4, 5, 6, 7}
	};
	private static final float[] LIGHT = {1f, 0.6f, 0.8f, 0.92f, 0.8f, 0.92f};

	private record Quad(Vector3f[] corners, float[] u, float[] v, float light) {
	}

	private ShapeThumbnail() {
	}

	static NativeImage draw(Shape shape, ShapeBaker.Baked baked, float yaw, int size) {
		List<Quad> quads = new ArrayList<>();
		Matrix4f view = new Matrix4f().rotateX(PITCH).rotateY(yaw * DEGREES);
		for (Shape.Node node : shape.nodes()) {
			collect(node, view, baked, quads);
		}
		float left = Float.MAX_VALUE;
		float top = Float.MAX_VALUE;
		float right = -Float.MAX_VALUE;
		float bottom = -Float.MAX_VALUE;
		for (Quad quad : quads) {
			for (Vector3f corner : quad.corners()) {
				left = Math.min(left, corner.x);
				top = Math.min(top, corner.y);
				right = Math.max(right, corner.x);
				bottom = Math.max(bottom, corner.y);
			}
		}
		int edge = size * SAMPLES;
		int[] pixels = new int[edge * edge];
		float[] depth = new float[edge * edge];
		Arrays.fill(depth, Float.MAX_VALUE);
		float scale = edge * (1f - 2f * MARGIN) / Math.max(0.5f, Math.max(right - left, bottom - top));
		float originX = edge / 2f - (left + right) / 2f * scale;
		float originY = edge / 2f - (top + bottom) / 2f * scale;
		for (Quad quad : quads) {
			for (Vector3f corner : quad.corners()) {
				corner.x = corner.x * scale + originX;
				corner.y = corner.y * scale + originY;
			}
			triangle(quad, 0, 1, 2, baked.texture(), pixels, depth, edge);
			triangle(quad, 0, 2, 3, baked.texture(), pixels, depth, edge);
		}
		return reduce(pixels, edge, size);
	}

	private static void collect(Shape.Node node, Matrix4f parent, ShapeBaker.Baked baked, List<Quad> quads) {
		float[] pose = {node.x, node.y, node.z, node.xRot, node.yRot, node.zRot, 1f, 1f, 1f};
		for (Shape.Channel channel : node.channels) {
			float value = channel.value(0f, 0f, false);
			switch (channel.property()) {
				case X -> pose[0] += value;
				case Y -> pose[1] += value;
				case Z -> pose[2] += value;
				case ROT_X -> pose[3] += value * DEGREES;
				case ROT_Y -> pose[4] += value * DEGREES;
				case ROT_Z -> pose[5] += value * DEGREES;
				case SCALE_X -> pose[6] *= value;
				case SCALE_Y -> pose[7] *= value;
				case SCALE_Z -> pose[8] *= value;
				case SCALE -> {
					pose[6] *= value;
					pose[7] *= value;
					pose[8] *= value;
				}
			}
		}
		Matrix4f matrix = new Matrix4f(parent).translate(pose[0], pose[1], pose[2]).rotateZ(pose[5]).rotateY(pose[4]).rotateX(pose[3]).scale(pose[6], pose[7], pose[8]);
		for (Shape.Box box : node.boxes) {
			addBox(box, matrix, baked, quads);
		}
		for (Shape.Node child : node.children) {
			collect(child, matrix, baked, quads);
		}
	}

	private static void addBox(Shape.Box box, Matrix4f matrix, ShapeBaker.Baked baked, List<Quad> quads) {
		int[] uv = baked.layout().get(box);
		boolean painted = uv != null;
		float w = painted ? Shape.Box.painted(box.width()) : box.width();
		float h = painted ? Shape.Box.painted(box.height()) : box.height();
		float d = painted ? Shape.Box.painted(box.depth()) : box.depth();
		float u = painted ? uv[0] : box.u();
		float v = painted ? uv[1] : box.v();
		float x0 = box.mirror() ? box.x() + box.width() : box.x();
		float x1 = box.mirror() ? box.x() : box.x() + box.width();
		float y1 = box.y() + box.height();
		float z1 = box.z() + box.depth();
		float[][] corners = {{x0, box.y(), box.z()}, {x1, box.y(), box.z()}, {x1, y1, box.z()}, {x0, y1, box.z()}, {x0, box.y(), z1}, {x1, box.y(), z1}, {x1, y1, z1}, {x0, y1, z1}};
		float[][] areas = {
			{u + d, v, u + d + w, v + d},
			{u + d + w, v + d, u + d + 2 * w, v},
			{u, v + d, u + d, v + d + h},
			{u + d, v + d, u + d + w, v + d + h},
			{u + d + w, v + d, u + 2 * d + w, v + d + h},
			{u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h}
		};
		for (int face = 0; face < FACES.length; face++) {
			Vector3f[] points = new Vector3f[4];
			for (int i = 0; i < 4; i++) {
				float[] corner = corners[FACES[face][i]];
				points[i] = matrix.transformPosition(new Vector3f(corner[0], corner[1], corner[2]));
			}
			float[] area = areas[face];
			quads.add(new Quad(points, scaled(baked.density(), area[2], area[0], area[0], area[2]), scaled(baked.density(), area[1], area[1], area[3], area[3]), painted ? 1f : LIGHT[face]));
		}
	}

	private static float[] scaled(int factor, float... values) {
		for (int i = 0; i < values.length; i++) {
			values[i] *= factor;
		}
		return values;
	}

	private static void triangle(Quad quad, int first, int second, int third, NativeImage texture, int[] pixels, float[] depth, int edge) {
		Vector3f a = quad.corners()[first];
		Vector3f b = quad.corners()[second];
		Vector3f c = quad.corners()[third];
		float area = (b.x - a.x) * (c.y - a.y) - (c.x - a.x) * (b.y - a.y);
		if (Math.abs(area) < 1.0e-4f) {
			return;
		}
		int fromX = Math.max(0, (int) Math.floor(Math.min(a.x, Math.min(b.x, c.x))));
		int toX = Math.min(edge - 1, (int) Math.ceil(Math.max(a.x, Math.max(b.x, c.x))));
		int fromY = Math.max(0, (int) Math.floor(Math.min(a.y, Math.min(b.y, c.y))));
		int toY = Math.min(edge - 1, (int) Math.ceil(Math.max(a.y, Math.max(b.y, c.y))));
		for (int y = fromY; y <= toY; y++) {
			for (int x = fromX; x <= toX; x++) {
				float px = x + 0.5f;
				float py = y + 0.5f;
				float weightB = ((px - a.x) * (c.y - a.y) - (c.x - a.x) * (py - a.y)) / area;
				float weightC = ((b.x - a.x) * (py - a.y) - (px - a.x) * (b.y - a.y)) / area;
				float weightA = 1f - weightB - weightC;
				if (weightA < 0f || weightB < 0f || weightC < 0f) {
					continue;
				}
				int index = y * edge + x;
				float z = weightA * a.z + weightB * b.z + weightC * c.z;
				if (z >= depth[index]) {
					continue;
				}
				int texelX = texel(weightA * quad.u()[first] + weightB * quad.u()[second] + weightC * quad.u()[third], quad.u()[1], quad.u()[0], texture.getWidth());
				int texelY = texel(weightA * quad.v()[first] + weightB * quad.v()[second] + weightC * quad.v()[third], quad.v()[0], quad.v()[2], texture.getHeight());
				int color = texture.getPixel(texelX, texelY);
				if (color >>> 24 < 26) {
					continue;
				}
				depth[index] = z;
				pixels[index] = 0xFF000000 | lit(color >> 16, quad.light()) << 16 | lit(color >> 8, quad.light()) << 8 | lit(color, quad.light());
			}
		}
	}

	private static int texel(float at, float from, float to, int limit) {
		int low = (int) Math.floor(Math.min(from, to));
		int high = Math.max(low, (int) Math.ceil(Math.max(from, to)) - 1);
		return Math.clamp(Math.clamp((int) Math.floor(at), low, high), 0, limit - 1);
	}

	private static int lit(int channel, float light) {
		return Math.round((channel & 0xFF) * light);
	}

	private static NativeImage reduce(int[] pixels, int edge, int size) {
		NativeImage image = new NativeImage(size, size, true);
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				int covered = 0;
				int red = 0;
				int green = 0;
				int blue = 0;
				for (int i = 0; i < SAMPLES * SAMPLES; i++) {
					int color = pixels[(y * SAMPLES + i / SAMPLES) * edge + x * SAMPLES + i % SAMPLES];
					if (color != 0) {
						covered++;
						red += color >> 16 & 0xFF;
						green += color >> 8 & 0xFF;
						blue += color & 0xFF;
					}
				}
				if (covered > 0) {
					image.setPixel(x, y, 255 * covered / (SAMPLES * SAMPLES) << 24 | red / covered << 16 | green / covered << 8 | blue / covered);
				}
			}
		}
		return image;
	}
}
