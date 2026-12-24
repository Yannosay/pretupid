import { BoxGeometry, Mesh, MeshBasicMaterial, NearestFilter, Texture, TextureLoader } from 'three'
import dirt from '@shared/minecraft/block/dirt.png'
import side from '@shared/minecraft/block/grass_block_side.png'
import top from '@shared/minecraft/block/grass_block_top.png'

const BLOCK = 16
const SHADE = { top: 1, bottom: 0.5, frontBack: 0.8, leftRight: 0.6 }

export interface GrassPlatform {
  mesh: Mesh
  dispose: () => void
}

function load(loader: TextureLoader, source: string): Texture {
  const texture = loader.load(source)
  texture.magFilter = NearestFilter
  texture.minFilter = NearestFilter
  texture.generateMipmaps = false
  return texture
}

export function createGrassPlatform(surfaceY: number): GrassPlatform {
  const loader = new TextureLoader()
  const textures = {
    side: load(loader, side),
    top: load(loader, top),
    bottom: load(loader, dirt)
  }
  const face = (map: Texture, shade: number) => {
    const material = new MeshBasicMaterial({ map })
    material.color.setScalar(shade)
    return material
  }
  const materials = [
    face(textures.side, SHADE.leftRight),
    face(textures.side, SHADE.leftRight),
    face(textures.top, SHADE.top),
    face(textures.bottom, SHADE.bottom),
    face(textures.side, SHADE.frontBack),
    face(textures.side, SHADE.frontBack)
  ]
  const geometry = new BoxGeometry(BLOCK, BLOCK, BLOCK)
  const mesh = new Mesh(geometry, materials)
  mesh.position.y = surfaceY - BLOCK / 2
  return {
    mesh,
    dispose() {
      geometry.dispose()
      materials.forEach((material) => material.dispose())
      Object.values(textures).forEach((texture) => texture.dispose())
    }
  }
}
