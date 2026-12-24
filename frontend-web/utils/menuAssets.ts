import logoFile from '@client-menu/logos.json'
import accessibility from '@shared/minecraft/gui/accessibility.png'
import button from '@shared/minecraft/gui/button.png'
import buttonHighlighted from '@shared/minecraft/gui/button_highlighted.png'
import edition from '@shared/minecraft/gui/edition.webp'
import friends from '@shared/minecraft/gui/friends.png'
import language from '@shared/minecraft/gui/language.png'
import minceraft from '@shared/minecraft/gui/minceraft.webp'
import minecraft from '@shared/minecraft/gui/minecraft.webp'
import realms from '@shared/minecraft/gui/realms.webp'
import accented from '@shared/minecraft/font/accented.png'
import ascii from '@shared/minecraft/font/ascii.png'
import glyphs from '@shared/minecraft/font/glyphs.json'
import apple from '@shared/minecraft/item/apple.png'
import brush from '@shared/minecraft/item/brush.png'
import cake from '@shared/minecraft/item/cake.png'
import cookie from '@shared/minecraft/item/cookie.png'
import diamond from '@shared/minecraft/item/diamond.png'
import diamondSword from '@shared/minecraft/item/diamond_sword.png'
import enderPearl from '@shared/minecraft/item/ender_pearl.png'
import goldenApple from '@shared/minecraft/item/golden_apple.png'
import nameTag from '@shared/minecraft/item/name_tag.png'
import spiderEye from '@shared/minecraft/item/spider_eye.png'
import sweetBerries from '@shared/minecraft/item/sweet_berries.png'
import totem from '@shared/minecraft/item/totem_of_undying.png'
import diamondOre from '@shared/minecraft/block/diamond_ore.png'
import dirt from '@shared/minecraft/block/dirt.png'
import netherrack from '@shared/minecraft/block/netherrack.png'
import pinkTulip from '@shared/minecraft/block/pink_tulip.png'
import poppy from '@shared/minecraft/block/poppy.png'
import tnt from '@shared/minecraft/block/tnt_side.png'
import speed from '@shared/minecraft/effect/speed.png'
import heart from '@shared/minecraft/hud/heart_full.png'
import pointer from '@shared/minecraft/painting/pointer.png'
import wanderer from '@shared/minecraft/painting/wanderer.png'
import pretupid from '@shared/branding/pretupid_logo_512x.png'
import { loadImage } from '@ui/blockTextures'

const GUI = { accessibility, button, buttonHighlighted, edition, friends, language, minceraft, minecraft, pretupid, realms }
const SPRITES: Record<string, string> = {
  'item/diamond': diamond,
  'item/brush': brush,
  'item/cake': cake,
  'item/cookie': cookie,
  'item/apple': apple,
  'item/name_tag': nameTag,
  'item/sweet_berries': sweetBerries,
  'item/spider_eye': spiderEye,
  'item/diamond_sword': diamondSword,
  'item/golden_apple': goldenApple,
  'item/ender_pearl': enderPearl,
  'item/totem_of_undying': totem,
  'block/diamond_ore': diamondOre,
  'block/pink_tulip': pinkTulip,
  'block/poppy': poppy,
  'block/tnt_side': tnt,
  'block/dirt': dirt,
  'block/netherrack': netherrack,
  'painting/pointer': pointer,
  'painting/wanderer': wanderer,
  'gui/sprites/hud/heart/full': heart,
  'mob_effect/speed': speed
}
const SPACE_WIDTH = 4
const LOGO_WIDTH = 1280

export const SPRITE_CHOICES = Object.keys(SPRITES)

export interface Glyph {
  sheet: 'ascii' | 'accented'
  x: number
  y: number
  width: number
  height: number
  ascent: number
}

export interface MenuAssets {
  gui: Record<keyof typeof GUI, HTMLImageElement>
  logos: Record<keyof typeof logoFile, HTMLCanvasElement>
  sprites: Record<string, HTMLImageElement>
  sheets: Record<Glyph['sheet'], HTMLImageElement>
  glyphs: Map<string, Glyph>
}

async function loadAll<K extends string>(sources: Record<K, string>): Promise<Record<K, HTMLImageElement>> {
  const entries = await Promise.all((Object.keys(sources) as K[]).map(async (key) => [key, await loadImage(sources[key])] as const))
  return Object.fromEntries(entries) as Record<K, HTMLImageElement>
}

function readGlyphs(sheet: Glyph['sheet'], image: HTMLImageElement, target: Map<string, Glyph>) {
  const { rows, height, ascent } = glyphs[sheet]
  const canvas = document.createElement('canvas')
  canvas.width = image.width
  canvas.height = image.height
  const context = canvas.getContext('2d', { willReadFrequently: true })
  if (!context) return
  context.drawImage(image, 0, 0)
  const { data } = context.getImageData(0, 0, image.width, image.height)
  rows.forEach((row, line) => {
    const characters = [...row]
    const cell = image.width / characters.length
    characters.forEach((character, column) => {
      if (character === '\u0000' || target.has(character)) return
      let width = 0
      for (let x = 0; x < cell; x++) {
        for (let y = 0; y < height; y++) {
          if (data[((line * height + y) * image.width + column * cell + x) * 4 + 3] > 0) width = x + 1
        }
      }
      target.set(character, { sheet, x: column * cell, y: line * height, width, height, ascent })
    })
  })
}

function drawLogo(name: keyof typeof logoFile): HTMLCanvasElement {
  const { width, height, parts } = logoFile[name]
  const cell = Math.ceil(LOGO_WIDTH / width)
  const canvas = document.createElement('canvas')
  canvas.width = width * cell
  canvas.height = height * cell
  const context = canvas.getContext('2d')
  if (!context) return canvas
  for (const [x, y, columns, rows, color] of parts as [number, number, number, number, string][]) {
    context.fillStyle = `#${color.slice(3)}${color.slice(1, 3)}`
    context.fillRect(x * cell, y * cell, columns * cell, rows * cell)
  }
  return canvas
}

export async function loadMenuAssets(): Promise<MenuAssets> {
  const [gui, sprites, sheets] = await Promise.all([loadAll(GUI), loadAll(SPRITES), loadAll({ ascii, accented })])
  const known = new Map<string, Glyph>()
  readGlyphs('ascii', sheets.ascii, known)
  readGlyphs('accented', sheets.accented, known)
  return { gui, logos: { pretupid: drawLogo('pretupid'), pretupid_text: drawLogo('pretupid_text') }, sprites, sheets, glyphs: known }
}

export function glyphAdvance(assets: MenuAssets, character: string, bold = false): number {
  if (character === ' ') return SPACE_WIDTH + (bold ? 1 : 0)
  const glyph = assets.glyphs.get(character) ?? assets.glyphs.get('?')
  return (glyph?.width ?? 0) + 1 + (bold ? 1 : 0)
}

export function textWidth(assets: MenuAssets, text: string, bold = false): number {
  let width = 0
  for (const character of text) width += glyphAdvance(assets, character, bold)
  return width
}
