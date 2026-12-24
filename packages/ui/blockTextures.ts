import amethyst from '@shared/minecraft/block/amethyst_block.png'
import cracks from '@shared/minecraft/block/destroy_stages.png'
import dirt from '@shared/minecraft/block/dirt.png'
import emerald from '@shared/minecraft/block/emerald_ore.png'
import gold from '@shared/minecraft/block/gold_ore.png'
import grass from '@shared/minecraft/block/grass_block_side.png'
import sand from '@shared/minecraft/block/sand.png'
import stone from '@shared/minecraft/block/stone.png'
import tnt from '@shared/minecraft/block/tnt_side.png'
import type { BlockId } from './blockWorld'

export const TEXTURE_SIZE = 16
export const BREAK_STAGES = 10
export const BLOCK_IMAGES: Record<BlockId, string> = { grass, dirt, stone, sand, amethyst, gold, emerald, tnt }

export interface BlockTextures {
  blocks: Record<BlockId, HTMLImageElement>
  cracks: HTMLImageElement
  palettes: Record<BlockId, string[]>
}

export function loadImage(source: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const image = new Image()
    image.onload = () => resolve(image)
    image.onerror = () => reject(new Error(`Could not load ${source.slice(0, 80)}`))
    image.src = source
  })
}

function palette(image: HTMLImageElement): string[] {
  const canvas = document.createElement('canvas')
  canvas.width = TEXTURE_SIZE
  canvas.height = TEXTURE_SIZE
  const context = canvas.getContext('2d', { willReadFrequently: true })
  if (!context) return ['#ffffff']
  context.drawImage(image, 0, 0)
  const { data } = context.getImageData(0, 0, TEXTURE_SIZE, TEXTURE_SIZE)
  const colors: string[] = []
  for (let i = 0; i < data.length; i += 4) {
    if (data[i + 3] > 0) colors.push(`rgb(${data[i]}, ${data[i + 1]}, ${data[i + 2]})`)
  }
  return colors
}

export async function loadBlockTextures(): Promise<BlockTextures> {
  const ids = Object.keys(BLOCK_IMAGES) as BlockId[]
  const [crackImage, ...images] = await Promise.all([loadImage(cracks), ...ids.map((id) => loadImage(BLOCK_IMAGES[id]))])
  const blocks = {} as Record<BlockId, HTMLImageElement>
  const palettes = {} as Record<BlockId, string[]>
  ids.forEach((id, index) => {
    blocks[id] = images[index]
    palettes[id] = palette(images[index])
  })
  return { blocks, cracks: crackImage, palettes }
}
