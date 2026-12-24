package net.pretupid.client.cosmetic.model;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

public final class ShapeBaker {
	private static final int MAX_TEXTURE_SIZE = 512;
	private static final int PADDING = 1;
	static final int DENSITY = 2;
	private static final float FRAMED_SIZE = 3f;

	private ShapeBaker() {
	}

	public record Baked(ModelPart root, NativeImage texture, Map<Shape.Box, int[]> layout, int density) {
	}

	public static Baked bake(Shape shape, NativeImage uploaded) {
		List<Shape.Box> painted = new ArrayList<>();
		for (Shape.Node node : shape.nodes()) {
			collect(node, painted, uploaded != null);
		}
		int baseWidth = uploaded == null ? 0 : uploaded.getWidth();
		int baseHeight = uploaded == null ? 0 : uploaded.getHeight();
		int width = Math.max(32, baseWidth);
		Map<Shape.Box, int[]> layout = null;
		int height = baseHeight;
		while (width <= MAX_TEXTURE_SIZE) {
			layout = pack(painted, width, baseHeight, MAX_TEXTURE_SIZE);
			if (layout != null) {
				height = Math.max(baseHeight, usedHeight(layout, painted));
				if (height <= width * 2) {
					break;
				}
			}
			width *= 2;
		}
		if (layout == null) {
			throw new IllegalStateException("Cosmetic shape does not fit into a " + MAX_TEXTURE_SIZE + " pixel texture");
		}
		height = Math.max(16, nextPowerOfTwo(Math.max(height, 1)));
		MeshDefinition mesh = humanoidSkeleton();
		PartDefinition anchor = switch (shape.anchor()) {
			case HEAD -> mesh.getRoot().getChild("head");
			case BODY -> mesh.getRoot().getChild("body");
			case ROOT -> mesh.getRoot();
		};
		for (Shape.Node node : shape.nodes()) {
			addNode(anchor, node, layout);
		}
		int density = uploaded == null ? DENSITY : 1;
		NativeImage texture = new NativeImage(width * density, height * density, true);
		if (uploaded != null) {
			for (int y = 0; y < baseHeight; y++) {
				for (int x = 0; x < baseWidth; x++) {
					texture.setPixel(x, y, uploaded.getPixel(x, y));
				}
			}
		}
		for (Shape.Box box : painted) {
			int[] uv = layout.get(box);
			paint(texture, uv[0], uv[1], box, density);
		}
		return new Baked(LayerDefinition.create(mesh, width, height).bakeRoot(), texture, layout, density);
	}

	static MeshDefinition humanoidSkeleton() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
		head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
		root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
		root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5f, 2f, 0f));
		root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5f, 2f, 0f));
		root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12f, 0f));
		root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12f, 0f));
		return mesh;
	}

	private static int nextPowerOfTwo(int value) {
		int result = 1;
		while (result < value) {
			result <<= 1;
		}
		return result;
	}

	private static void collect(Shape.Node node, List<Shape.Box> painted, boolean textured) {
		for (Shape.Box box : node.boxes) {
			if (!textured || !box.textured()) {
				painted.add(box);
			}
		}
		for (Shape.Node child : node.children) {
			collect(child, painted, textured);
		}
	}

	private static void addNode(PartDefinition parent, Shape.Node node, Map<Shape.Box, int[]> layout) {
		CubeListBuilder cubes = CubeListBuilder.create();
		for (Shape.Box box : node.boxes) {
			int[] uv = layout.get(box);
			cubes.mirror(box.mirror());
			if (uv == null) {
				cubes.texOffs(box.u(), box.v()).addBox(box.x(), box.y(), box.z(), box.width(), box.height(), box.depth());
				continue;
			}
			float width = Shape.Box.painted(box.width());
			float height = Shape.Box.painted(box.height());
			float depth = Shape.Box.painted(box.depth());
			float growX = (box.width() - width) / 2f;
			float growY = (box.height() - height) / 2f;
			float growZ = (box.depth() - depth) / 2f;
			cubes.texOffs(uv[0], uv[1]).addBox(box.x() + growX, box.y() + growY, box.z() + growZ, width, height, depth, new CubeDeformation(growX, growY, growZ));
		}
		PartDefinition part = parent.addOrReplaceChild(node.name, cubes, PartPose.offsetAndRotation(node.x, node.y, node.z, node.xRot, node.yRot, node.zRot));
		for (Shape.Node child : node.children) {
			addNode(part, child, layout);
		}
	}

	private static int usedHeight(Map<Shape.Box, int[]> layout, List<Shape.Box> boxes) {
		int used = 0;
		for (Shape.Box box : boxes) {
			int[] uv = layout.get(box);
			used = Math.max(used, uv[1] + box.footprintHeight() + PADDING);
		}
		return used;
	}

	private static Map<Shape.Box, int[]> pack(List<Shape.Box> boxes, int width, int top, int maxHeight) {
		List<Shape.Box> order = new ArrayList<>(boxes);
		order.sort((a, b) -> Integer.compare(b.footprintHeight(), a.footprintHeight()));
		Map<Shape.Box, int[]> layout = new IdentityHashMap<>();
		int x = 0;
		int y = top;
		int rowHeight = 0;
		for (Shape.Box box : order) {
			int boxWidth = box.footprintWidth() + PADDING;
			int boxHeight = box.footprintHeight() + PADDING;
			if (boxWidth > width) {
				return null;
			}
			if (x + boxWidth > width) {
				x = 0;
				y += rowHeight;
				rowHeight = 0;
			}
			if (y + boxHeight > maxHeight) {
				return null;
			}
			layout.put(box, new int[] {x, y});
			x += boxWidth;
			rowHeight = Math.max(rowHeight, boxHeight);
		}
		return layout;
	}

	private static void paint(NativeImage image, int u, int v, Shape.Box box, int density) {
		float w = Shape.Box.painted(box.width());
		float h = Shape.Box.painted(box.height());
		float d = Shape.Box.painted(box.depth());
		paintFace(image, box, Pattern.Face.TOP, u + d, v, w, d, density);
		paintFace(image, box, Pattern.Face.BOTTOM, u + d + w, v, w, d, density);
		paintFace(image, box, Pattern.Face.EAST, u, v + d, d, h, density);
		paintFace(image, box, Pattern.Face.NORTH, u + d, v + d, w, h, density);
		paintFace(image, box, Pattern.Face.WEST, u + d + w, v + d, d, h, density);
		paintFace(image, box, Pattern.Face.SOUTH, u + 2 * d + w, v + d, w, h, density);
	}

	private static void paintFace(NativeImage image, Shape.Box box, Pattern.Face face, float left, float top, float width, float height, int density) {
		Pattern pattern = box.pattern();
		int texelsWide = Math.max(1, Math.round(width * density));
		int texelsHigh = Math.max(1, Math.round(height * density));
		int startX = Math.round(left * density);
		int startY = Math.round(top * density);
		int cellsWide = (texelsWide + density - 1) / density;
		int cellsHigh = (texelsHigh + density - 1) / density;
		boolean framed = Math.min(width, height) >= FRAMED_SIZE && pattern != Pattern.RIM;
		for (int ty = 0; ty < texelsHigh; ty++) {
			for (int tx = 0; tx < texelsWide; tx++) {
				int px = startX + tx;
				int py = startY + ty;
				if (px >= image.getWidth() || py >= image.getHeight()) {
					continue;
				}
				int fx = tx / density;
				int fy = ty / density;
				int hash = hash(px, py);
				int color = pattern.useAccent(face, fx, fy, cellsWide, cellsHigh, hash((int) left + fx, (int) top + fy)) ? box.accent() : box.color();
				if (pattern.shaded()) {
					float light = face.light;
					if (face.vertical() && texelsHigh > 1) {
						light *= 1.07f - 0.16f * ty / (texelsHigh - 1f);
					}
					if (framed && (tx == 0 || ty == 0 || tx == texelsWide - 1 || ty == texelsHigh - 1)) {
						light *= face == Pattern.Face.TOP ? 1.06f : 0.9f;
					}
					light *= 1f + ((hash & 7) - 3.5f) * 0.012f;
					color = scale(color, light);
				}
				image.setPixel(px, py, color);
			}
		}
	}

	private static int hash(int x, int y) {
		int h = x * 374761393 + y * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		return h ^ (h >>> 16);
	}

	private static int scale(int argb, float factor) {
		int a = argb >>> 24;
		int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * factor));
		int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * factor));
		int b = Math.min(255, Math.round((argb & 0xFF) * factor));
		return a << 24 | r << 16 | g << 8 | b;
	}
}
