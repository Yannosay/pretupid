export type PlayerPart = 'head' | 'body' | 'right_arm' | 'left_arm' | 'right_leg' | 'left_leg'

interface PlayerPartModel {
  pivot: Vec3
  quads: BakedQuad[]
}

const SKIN_SIZE = 64
const UV_INSET = 0.2 / SKIN_SIZE

function insetUvs(uvs: number[]): number[] {
  const centers = [0, 1].map((axis) => (uvs[axis]! + uvs[axis + 4]!) / 2)
  return uvs.map((value, index) => value + Math.sign(centers[index % 2]! - value) * UV_INSET)
}

function skinCube(from: Vec3, size: Vec3, uv: [number, number], grow = 0): BakedQuad[] {
  const quads = cubeQuads({ from, size, color: '#FFFFFF', accent: '#FFFFFF', pattern: 'solid' }, uv[0], uv[1], SKIN_SIZE, SKIN_SIZE)
  return quads.map((quad) => ({
    ...quad,
    uvs: insetUvs(quad.uvs),
    positions: quad.positions.map((value, index) => {
      const axis = index % 3
      const center = from[axis]! + size[axis]! / 2
      return value + Math.sign(value - center) * grow
    })
  }))
}

function part(pivot: Vec3, from: Vec3, size: Vec3, uv: [number, number], outerUv: [number, number], grow = 0.25): PlayerPartModel {
  return { pivot, quads: [...skinCube(from, size, uv), ...skinCube(from, size, outerUv, grow)] }
}

export const PLAYER_MODEL: Record<PlayerPart, PlayerPartModel> = {
  head: part([0, 0, 0], [-4, -8, -4], [8, 8, 8], [0, 0], [32, 0], 0.5),
  body: part([0, 0, 0], [-4, 0, -2], [8, 12, 4], [16, 16], [16, 32]),
  right_arm: part([-5, 2, 0], [-3, -2, -2], [4, 12, 4], [40, 16], [40, 32]),
  left_arm: part([5, 2, 0], [-1, -2, -2], [4, 12, 4], [32, 48], [48, 48]),
  right_leg: part([-1.9, 12, 0], [-2, 0, -2], [4, 12, 4], [0, 16], [0, 32]),
  left_leg: part([1.9, 12, 0], [-2, 0, -2], [4, 12, 4], [16, 48], [0, 48])
}
