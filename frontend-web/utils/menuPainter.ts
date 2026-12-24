import { glyphAdvance, textWidth, type Glyph, type MenuAssets } from '~/utils/menuAssets'
import { drawMenuEffect } from '~/utils/menuEffects'
import { elementBox, elementText, elementTurn, hoverEffect, ICON_COUNT, LOGO_STYLES, STAGE_HEIGHT, STAGE_WIDTH, textScale, VERSION_LINES, type MenuBox, type MenuColor, type MenuItem, type MenuPreset, type MenuScene } from '~/utils/menuStudio'

type Rgba = [number, number, number, number]
type Context = CanvasRenderingContext2D

const BUTTON_BORDER = 3
const PANEL_PADDING = 6
const NEWS_BODY = 62
const BLOCK_SIZE = 32
const TEXT_LOGO_SCALE = 4
const WHITE: Rgba = [255, 255, 255, 1]
const GRAY: Rgba = [163, 171, 185, 1]
const ACCENT: Rgba = [147, 153, 245, 1]
const ONLINE: Rgba = [79, 201, 122, 1]
const FRIENDS = ['Alex', 'Efe']
const NEWS = { label: '1 new', title: 'Main menu editor', summary: 'Make the start page your own' }

const CHROMA_SPREAD = 0.25
const CHROMA_STEPS = 64
const HOVER_SECONDS = 0.12
const MAX_TINTED = 256
let chromaTime = 0

function chroma(phase: number, alpha: number): Rgba {
  const hue = (Math.round((chromaTime / 4 + phase) * CHROMA_STEPS) % CHROMA_STEPS) / CHROMA_STEPS
  const channel = (offset: number) => {
    const k = (offset + hue * 6) % 6
    return Math.round(255 * (1 - 0.6 * Math.max(0, Math.min(k, 4 - k, 1))))
  }
  return [channel(5), channel(3), channel(1), alpha]
}

function parse(color: MenuColor | undefined, fallback: Rgba, phase = 0): Rgba {
  const value = typeof color === 'object' ? color.argb : color
  if (!value || !/^#[0-9a-f]{8}$/i.test(value)) return fallback
  const at = (index: number) => parseInt(value.slice(index, index + 2), 16)
  return typeof color === 'object' && color.chroma ? chroma(phase, at(1) / 255) : [at(3), at(5), at(7), at(1) / 255]
}

function mix(from: Rgba, to: Rgba, amount: number): Rgba {
  const blend = (index: 0 | 1 | 2) => Math.round(from[index] + (to[index] - from[index]) * amount)
  return [blend(0), blend(1), blend(2), from[3]]
}

const brighten = (color: Rgba, amount: number) => mix(color, WHITE, amount)
const darken = (color: Rgba, amount: number) => mix(color, [0, 0, 0, 1], amount)
const fade = (color: Rgba, factor: number): Rgba => [color[0], color[1], color[2], color[3] * factor]
const css = (color: Rgba) => `rgba(${color[0]}, ${color[1]}, ${color[2]}, ${color[3]})`

export class MenuPainter {
  private readonly tinted = new Map<string, HTMLCanvasElement>()
  private readonly hovers = new WeakMap<MenuItem, number>()
  private paintedAt = 0

  constructor(
    private readonly context: Context,
    private readonly assets: MenuAssets
  ) {}

  paint(menu: MenuPreset, scale: number, seconds: number, hovered: MenuItem | null, animated: boolean) {
    const { context } = this
    const step = animated ? Math.max(0, seconds - this.paintedAt) / HOVER_SECONDS : 1
    this.paintedAt = seconds
    chromaTime = seconds
    if (this.tinted.size > MAX_TINTED) this.tinted.clear()
    context.setTransform(1, 0, 0, 1, 0, 0)
    context.clearRect(0, 0, context.canvas.width, context.canvas.height)
    context.scale(scale, scale)
    context.imageSmoothingEnabled = false
    this.background(menu.background, seconds)
    for (const buttons of [false, true]) {
      for (const item of menu.elements) {
        if ((item.type === 'BUTTON') !== buttons) continue
        this.hovers.set(item, Math.min(1, Math.max(0, (this.hovers.get(item) ?? 0) + (item === hovered ? step : -step))))
        this.element(item, seconds, item === hovered)
      }
    }
  }

  private rect(x: number, y: number, width: number, height: number, color: Rgba) {
    if (color[3] <= 0) return
    this.context.fillStyle = css(color)
    this.context.fillRect(x, y, width, height)
  }

  private border(x: number, y: number, width: number, height: number, color: Rgba) {
    this.rect(x, y, width, 1, color)
    this.rect(x, y + height - 1, width, 1, color)
    this.rect(x, y + 1, 1, height - 2, color)
    this.rect(x + width - 1, y + 1, 1, height - 2, color)
  }

  private gradient(x: number, y: number, width: number, height: number, top: Rgba, bottom: Rgba) {
    const gradient = this.context.createLinearGradient(0, y, 0, y + height)
    gradient.addColorStop(0, css(top))
    gradient.addColorStop(1, css(bottom))
    this.context.fillStyle = gradient
    this.context.fillRect(x, y, width, height)
  }

  private background(scene: MenuScene, seconds: number) {
    const { context } = this
    if (scene.backdrop === 'COLOR' || scene.backdrop === 'IMAGE') {
      this.gradient(0, 0, STAGE_WIDTH, STAGE_HEIGHT, parse(scene.top, [33, 31, 46, 1]), parse(scene.bottom, [21, 19, 30, 1], CHROMA_SPREAD))
    } else if (scene.backdrop === 'BLOCK') {
      const texture = this.assets.sprites[scene.block ?? 'block/dirt'] ?? this.assets.sprites['block/dirt']!
      for (let y = 0; y < STAGE_HEIGHT; y += BLOCK_SIZE) {
        for (let x = 0; x < STAGE_WIDTH; x += BLOCK_SIZE) context.drawImage(texture, x, y, BLOCK_SIZE, BLOCK_SIZE)
      }
    }
    this.rect(0, 0, STAGE_WIDTH, STAGE_HEIGHT, parse(scene.tint, [0, 0, 0, 0]))
    if (scene.flicker) {
      const wave = Math.sin(seconds * 7.3) * Math.sin(seconds * 3.1) * Math.sin(seconds * 13.7)
      this.rect(0, 0, STAGE_WIDTH, STAGE_HEIGHT, [0, 0, 0, (26 + 70 * Math.max(0, wave)) / 255])
    }
    this.vignette((scene.vignette ?? 0) / 100)
    drawMenuEffect(context, scene.effect ?? 'NONE', css(parse(scene.effect_color, WHITE)), scene.effect_amount ?? 40, seconds, STAGE_WIDTH, STAGE_HEIGHT)
  }

  private vignette(strength: number) {
    if (strength <= 0) return
    const edge = (230 / 255) * strength
    this.gradient(0, 0, STAGE_WIDTH, STAGE_HEIGHT / 3, [0, 0, 0, edge], [0, 0, 0, 0])
    this.gradient(0, (STAGE_HEIGHT * 2) / 3, STAGE_WIDTH, STAGE_HEIGHT / 3, [0, 0, 0, 0], [0, 0, 0, edge])
    const side = STAGE_WIDTH / 4
    for (let x = 0; x < side; x += 2) {
      const falloff = 1 - x / side
      const shade: Rgba = [0, 0, 0, edge * 0.8 * falloff * falloff]
      this.rect(x, 0, 2, STAGE_HEIGHT, shade)
      this.rect(STAGE_WIDTH - x - 2, 0, 2, STAGE_HEIGHT, shade)
    }
  }

  private sheet(name: Glyph['sheet'], color: Rgba): HTMLCanvasElement {
    const key = `${name} ${color[0]} ${color[1]} ${color[2]}`
    const known = this.tinted.get(key)
    if (known) return known
    const canvas = this.tint(this.assets.sheets[name], color)
    this.tinted.set(key, canvas)
    return canvas
  }

  private tint(image: HTMLImageElement | HTMLCanvasElement, color: Rgba): HTMLCanvasElement {
    const canvas = document.createElement('canvas')
    canvas.width = image.width
    canvas.height = image.height
    const context = canvas.getContext('2d')!
    context.drawImage(image, 0, 0)
    context.globalCompositeOperation = 'multiply'
    context.fillStyle = css([color[0], color[1], color[2], 1])
    context.fillRect(0, 0, image.width, image.height)
    context.globalCompositeOperation = 'destination-in'
    context.drawImage(image, 0, 0)
    return canvas
  }

  private text(text: string, x: number, y: number, color: Rgba, options: { scale?: number; shadow?: boolean; bold?: boolean } = {}) {
    const { context } = this
    const { scale = 1, shadow = false, bold = false } = options
    context.save()
    context.globalAlpha *= color[3]
    context.translate(x, y)
    context.scale(scale, scale)
    if (shadow) this.glyphs(text, 1, 1, [color[0] >> 2, color[1] >> 2, color[2] >> 2, 1], bold)
    this.glyphs(text, 0, 0, color, bold)
    context.restore()
  }

  private glyphs(text: string, x: number, y: number, color: Rgba, bold: boolean) {
    let cursor = x
    for (const character of text) {
      const glyph = character === ' ' ? null : (this.assets.glyphs.get(character) ?? this.assets.glyphs.get('?'))
      if (glyph && glyph.width > 0) {
        const sheet = this.sheet(glyph.sheet, color)
        const top = y + 7 - glyph.ascent
        for (let pass = 0; pass <= (bold ? 1 : 0); pass++) {
          this.context.drawImage(sheet, glyph.x, glyph.y, glyph.width, glyph.height, cursor + pass, top, glyph.width, glyph.height)
        }
      }
      cursor += glyphAdvance(this.assets, character, bold)
    }
  }

  private shorten(text: string, room: number): string {
    if (textWidth(this.assets, text) <= room) return text
    let end = text.length
    while (end > 0 && textWidth(this.assets, `${text.slice(0, end)}...`) > room) end--
    return end > 0 ? `${text.slice(0, end)}...` : ''
  }

  private split(text: string, room: number): string[] {
    const lines: string[] = []
    let line = ''
    for (const word of text.split(' ')) {
      const next = line ? `${line} ${word}` : word
      if (line && textWidth(this.assets, next) > room) {
        lines.push(line)
        line = word
      } else {
        line = next
      }
    }
    return line ? [...lines, line] : lines
  }

  private vanilla(x: number, y: number, width: number, height: number, hovered: boolean, color = WHITE) {
    const plain = hovered ? this.assets.gui.buttonHighlighted : this.assets.gui.button
    const image = this.colored(plain, color)
    const columns = this.slices(width, image.width)
    const rows = this.slices(height, image.height)
    for (const [sourceY, targetY, sizeY] of rows) {
      for (const [sourceX, targetX, sizeX] of columns) {
        this.context.drawImage(image, sourceX, sourceY, sizeX, sizeY, x + targetX, y + targetY, sizeX, sizeY)
      }
    }
  }

  private slices(size: number, source: number): [number, number, number][] {
    if (size === source) return [[0, 0, size]]
    const border = Math.min(BUTTON_BORDER, size / 2)
    const parts: [number, number, number][] = [[0, 0, border]]
    const inner = source - BUTTON_BORDER * 2
    for (let at = border; at < size - border; at += inner) parts.push([BUTTON_BORDER, at, Math.min(inner, size - border - at)])
    parts.push([source - border, size - border, border])
    return parts
  }

  private element(item: MenuItem, seconds: number, hovered: boolean) {
    const { context } = this
    const placed = elementBox(item, this.assets)
    context.save()
    context.globalAlpha = (item.opacity ?? 100) / 100
    this.motion(item, placed, seconds)
    this.hover(item, placed, seconds)
    const box = this.stretch(item, placed)
    switch (item.type) {
      case 'LOGO':
        this.logo(item, box)
        break
      case 'SPLASH':
      case 'TEXT':
        this.text(elementText(item), box.x, box.y, this.tone(item, parse(item.color, item.type === 'SPLASH' ? [255, 255, 0, 1] : WHITE)), { scale: textScale(item, this.assets), shadow: item.type === 'SPLASH' || item.shadow !== false, bold: item.bold })
        break
      case 'BUTTON':
        this.button(item, box, hovered && hoverEffect(item) === 'STANDARD')
        break
      case 'SPRITE':
        this.sprite(item.sprite, box.x, box.y, box.width, box.height, this.tone(item, WHITE))
        break
      case 'ICONS':
        this.icons(item, box)
        break
      case 'ACCOUNT':
        this.account(box)
        break
      case 'NEWS':
        this.news(box)
        break
      case 'VERSION':
        this.version(item, box, placed)
        break
      case 'BOX':
        this.rect(box.x, box.y, box.width, box.height, this.tone(item, parse(item.fill, [0, 0, 0, 0x90 / 255])))
        this.border(box.x, box.y, box.width, box.height, parse(item.color, [255, 255, 255, 0x30 / 255]))
        break
      case 'IMAGE':
        this.picture(box)
        break
    }
    context.restore()
  }

  private progress(item: MenuItem): number {
    const progress = this.hovers.get(item) ?? 0
    return progress * progress * (3 - 2 * progress)
  }

  private tone(item: MenuItem, base: Rgba): Rgba {
    if (hoverEffect(item) !== 'COLOR') return base
    const target = parse(item.hover_color, ACCENT)
    const amount = this.progress(item)
    return [...mix(base, target, amount).slice(0, 3), base[3] + (target[3] - base[3]) * amount] as Rgba
  }

  private hover(item: MenuItem, box: MenuBox, seconds: number) {
    const progress = this.progress(item)
    if (progress <= 0) return
    const { context } = this
    const centerX = box.x + box.width / 2
    const centerY = box.y + box.height / 2
    const effect = hoverEffect(item)
    const reach = progress * Math.min(0.1, 12 / Math.max(box.width, box.height))
    if (effect === 'LIFT') context.translate(0, -3 * progress)
    else if (effect === 'SLIDE') context.translate(5 * progress, 0)
    else if (effect === 'SHAKE') context.translate(Math.sin(seconds * 60) * 1.5 * progress, 0)
    else if (effect === 'GROW' || effect === 'SHRINK' || effect === 'TILT') {
      const scale = effect === 'GROW' ? 1 + reach : effect === 'SHRINK' ? 1 - reach : 1
      context.translate(centerX, centerY)
      context.scale(scale, scale)
      if (effect === 'TILT') context.rotate((4 * progress * Math.PI) / 180)
      context.translate(-centerX, -centerY)
    } else if (effect === 'OUTLINE') {
      const color = fade(parse(item.hover_color, ACCENT), progress)
      for (const gap of [2, 3]) this.border(box.x - gap, box.y - gap, box.width + 2 * gap, box.height + 2 * gap, color)
    }
  }

  private stretch(item: MenuItem, box: MenuBox): MenuBox {
    const x = (item.stretch_x ?? 100) / 100
    const y = (item.stretch_y ?? 100) / 100
    if (x === 1 && y === 1) return box
    this.context.translate(box.x, box.y)
    this.context.scale(x, y)
    return { x: 0, y: 0, width: box.width / x, height: box.height / y }
  }

  private picture(box: MenuBox) {
    this.rect(box.x, box.y, box.width, box.height, [0, 0, 0, 0.38])
    this.border(box.x, box.y, box.width, box.height, [255, 255, 255, 0.5])
    const label = this.shorten('Your image', box.width - 6)
    this.text(label, Math.floor(box.x + (box.width - textWidth(this.assets, label)) / 2), Math.floor(box.y + (box.height - 8) / 2), WHITE, { shadow: true })
  }

  private motion(item: MenuItem, box: MenuBox, seconds: number) {
    let tilt = elementTurn(item)
    let scale = item.type === 'SPLASH' ? 1 - 0.06 * Math.abs(Math.sin(seconds * Math.PI * 2)) : 1
    let dx = 0
    let dy = 0
    const pace = (seconds * (item.motion_speed ?? 100)) / 100
    const offset = (item.motion_offset ?? 0) / 100
    const cycle = offset * Math.PI * 2
    const strength = (item.motion_strength ?? 100) / 100
    let travel = 0
    if (item.motion === 'FLOAT') travel = -Math.sin(pace * 1.5 + cycle + box.x * 0.03) * 3 * strength
    else if (item.motion === 'PULSE') scale *= Math.max(0.05, 1 + 0.04 * strength * Math.sin(pace * 2.6 + cycle))
    else if (item.motion === 'SWAY') tilt += Math.sin(pace * 1.6 + cycle + box.x * 0.03) * 5 * strength
    else if (item.motion === 'SHAKE') {
      const moment = pace + cycle / 0.9
      const burst = Math.max(0, Math.sin(moment * 0.9) * Math.sin(moment * 2.3)) * strength
      dx = Math.sin(moment * 71) * 2.2 * burst
      dy = Math.cos(moment * 63) * 1.6 * burst
    } else if (item.motion === 'SPIN') tilt += ((pace * 45 + offset * 360) % 360) * (item.motion_reverse ? -1 : 1)
    else if (item.motion === 'BOUNCE') travel = Math.abs(Math.sin(pace * 2.6 + cycle / 2)) * 7 * strength
    if (travel) {
      const direction = ((item.motion_direction ?? 0) * Math.PI) / 180
      dx = Math.sin(direction) * travel
      dy = -Math.cos(direction) * travel
    }
    const centerX = box.x + box.width / 2
    const centerY = box.y + box.height / 2
    this.context.translate(centerX + dx, centerY + dy)
    this.context.rotate((tilt * Math.PI) / 180)
    this.context.scale(scale, scale)
    this.context.translate(-centerX, -centerY)
  }

  private logo(item: MenuItem, box: MenuBox) {
    const { context } = this
    const scale = item.scale ?? 1
    const color = this.tone(item, parse(item.color, WHITE))
    const style = item.logo_style ?? 'MINECRAFT'
    if (style === 'IMAGE') {
      this.picture(box)
    } else if (style === 'WORDMARK' || style === 'MINCERAFT' || style === 'EDITION' || style === 'REALMS') {
      const image = this.logoImage(style === 'WORDMARK' ? 'minecraft' : (style.toLowerCase() as 'minceraft' | 'edition' | 'realms'), color)
      const { width, height } = LOGO_STYLES[style]!
      context.imageSmoothingEnabled = true
      context.drawImage(image, 0, 0, image.width, (image.width * height) / width, box.x, box.y, box.width, box.height)
      context.imageSmoothingEnabled = false
    } else if (style === 'PRETUPID' || style === 'PRETUPID_TEXT') {
      context.imageSmoothingEnabled = true
      context.imageSmoothingQuality = 'high'
      context.drawImage(this.logoImage(style.toLowerCase() as 'pretupid' | 'pretupid_text', color), box.x, box.y, box.width, box.height)
      context.imageSmoothingEnabled = false
    } else if (style === 'TEXT') {
      const size = TEXT_LOGO_SCALE * scale
      const dark = darken(color, 0.62)
      for (let depth = 3; depth > 0; depth--) this.text(elementText(item), box.x, box.y + depth * size * 0.22, dark, { scale: size, bold: true })
      this.text(elementText(item), box.x, box.y, color, { scale: size, bold: true })
    } else {
      const title = this.logoImage('minecraft', color)
      const edition = this.logoImage('edition', color)
      context.imageSmoothingEnabled = true
      context.drawImage(title, 0, 0, title.width, (title.height * 44) / 64, box.x, box.y, 256 * scale, 44 * scale)
      context.drawImage(edition, 0, 0, edition.width, (edition.height * 14) / 16, box.x + 64 * scale, box.y + 37 * scale, 128 * scale, 14 * scale)
      context.imageSmoothingEnabled = false
    }
  }

  private logoImage(name: 'minecraft' | 'edition' | 'minceraft' | 'realms' | 'pretupid' | 'pretupid_text', color: Rgba): HTMLCanvasElement {
    const key = `${name} ${color[0]} ${color[1]} ${color[2]}`
    let image = this.tinted.get(key)
    if (!image) {
      image = this.tint(name === 'pretupid' || name === 'pretupid_text' ? this.assets.logos[name] : this.assets.gui[name], color)
      this.tinted.set(key, image)
    }
    return image
  }

  private button(item: MenuItem, box: MenuBox, hovered: boolean) {
    const { x, y, width, height } = box
    const style = item.button_style ?? 'VANILLA'
    const fill = this.tone(item, parse(item.fill, [56, 52, 77, 1]))
    const raised = brighten(fill, 0.16)
    const color = style === 'PLAIN' ? this.tone(item, parse(item.color, WHITE)) : parse(item.color, WHITE)
    if (style === 'VANILLA') {
      this.vanilla(x, y, width, height, hovered, this.tone(item, WHITE))
    } else if (style === 'SLAB') {
      this.rect(x, y, width, height, hovered ? raised : fill)
      this.rect(x, y + height - 2, width, 2, [0, 0, 0, fill[3] / 4])
    } else if (style === 'GLASS') {
      this.rect(x, y, width, height, fade(fill, hovered ? 0.8 : 0.5))
      this.border(x, y, width, height, fade(color, hovered ? 1 : 0.3))
    } else if (style === 'OUTLINE') {
      if (hovered) this.rect(x, y, width, height, fade(fill, 0.45))
      this.border(x, y, width, height, hovered ? raised : fill)
      this.border(x + 1, y + 1, width - 2, height - 2, hovered ? raised : fill)
    } else if (style === 'IMAGE') {
      this.rect(x, y, width, height, [0, 0, 0, 0.38])
      this.border(x, y, width, height, [255, 255, 255, hovered ? 1 : 0.5])
    } else if (style === 'CLASSIC') {
      const base = hovered ? mix(fill, [126, 136, 191, 1], 0.55) : fill
      this.rect(x, y, width, height, [0, 0, 0, 1])
      this.gradient(x + 1, y + 1, width - 2, height - 2, brighten(base, 0.12), darken(base, 0.2))
      this.rect(x + 1, y + 1, width - 2, 1, brighten(base, 0.45))
      this.rect(x + 1, y + 1, 1, height - 2, brighten(base, 0.45))
      this.rect(x + 1, y + height - 3, width - 2, 2, darken(base, 0.45))
      this.rect(x + width - 2, y + 1, 1, height - 2, darken(base, 0.45))
    }
    const plain = style === 'PLAIN'
    const icon = item.sprite && height >= 14 ? Math.min(16, height - 4) : 0
    const label = this.shorten(elementText(item), width - 8 - (icon ? icon + 4 : 0))
    const content = textWidth(this.assets, label) + (icon ? icon + 4 : 0)
    let left = plain ? x + 4 + (hovered ? 4 : 0) : Math.floor(x + (width - content) / 2)
    if (icon) {
      this.sprite(item.sprite, left, y + Math.floor((height - icon) / 2), icon)
      left += icon + 4
    }
    this.text(label, left, y + Math.floor((height - 8) / 2), plain && hovered ? ACCENT : color, { shadow: ['VANILLA', 'PLAIN', 'CLASSIC', 'IMAGE'].includes(style) })
  }

  private colored(image: HTMLImageElement, color: Rgba): HTMLImageElement | HTMLCanvasElement {
    return color[0] + color[1] + color[2] === 765 ? image : this.tint(image, color)
  }

  private sprite(name: string | undefined, x: number, y: number, width: number, height = width, color = WHITE) {
    const source = this.assets.sprites[name ?? 'item/diamond']
    if (!source) return
    const image = this.colored(source, color)
    const scale = Math.min(width / image.width, height / image.height)
    const drawnWidth = image.width * scale
    const drawnHeight = image.height * scale
    this.context.drawImage(image, x + (width - drawnWidth) / 2, y + (height - drawnHeight) / 2, drawnWidth, drawnHeight)
  }

  private icons(item: MenuItem, box: MenuBox) {
    const { friends, language, accessibility, pretupid } = this.assets.gui
    const images = [friends, language, accessibility, pretupid]
    for (let index = 0; index < ICON_COUNT; index++) {
      const x = box.x + (item.vertical ? 0 : index * 24)
      const y = box.y + (item.vertical ? index * 24 : 0)
      this.vanilla(x, y, 20, 20, false)
      this.context.imageSmoothingEnabled = index === ICON_COUNT - 1
      this.context.drawImage(images[index]!, x + 2, y + 2, 16, 16)
      this.context.imageSmoothingEnabled = false
    }
  }

  private panel(box: MenuBox) {
    this.rect(box.x, box.y, box.width, box.height, [0, 0, 0, 0x90 / 255])
    this.border(box.x, box.y, box.width, box.height, [255, 255, 255, 0x30 / 255])
  }

  private account(box: MenuBox) {
    this.panel(box)
    const x = box.x + PANEL_PADDING
    let y = box.y + PANEL_PADDING
    this.text('Steve', x, y, WHITE)
    this.rect(x, y + 13, 4, 4, ONLINE)
    this.text(this.shorten('Connected to Pretupid', box.width - 2 * PANEL_PADDING - 8), x + 8, y + 11, GRAY)
    y += 26
    this.text(`Friends online: ${FRIENDS.length}`, x, y, WHITE)
    y += 12
    for (const name of FRIENDS) {
      this.rect(x, y + 3, 3, 3, ONLINE)
      this.text(name, x + 6, y, [208, 212, 220, 1])
      y += 10
    }
  }

  private news(box: MenuBox) {
    this.panel(box)
    const x = box.x + PANEL_PADDING
    const width = box.width - 2 * PANEL_PADDING
    const top = box.y + PANEL_PADDING
    this.text(NEWS.label, x, top, ACCENT)
    this.split(NEWS.title, width).slice(0, 2).forEach((line, index) => this.text(line, x, top + 12 + index * 10, WHITE, { shadow: true }))
    this.split(NEWS.summary, width).slice(0, 2).forEach((line, index) => this.text(line, x, top + 36 + index * 10, GRAY))
    this.vanilla(x, box.y + NEWS_BODY, width, 20, false)
    const label = 'Read news'
    this.text(label, Math.floor(x + (width - textWidth(this.assets, label)) / 2), box.y + NEWS_BODY + 6, WHITE, { shadow: true })
  }

  private version(item: MenuItem, box: MenuBox, placed: MenuBox) {
    const color = parse(item.color, WHITE)
    const right = placed.x + placed.width / 2 > STAGE_WIDTH / 2
    const scale = item.scale ?? 1
    VERSION_LINES.forEach((line, index) => {
      this.text(line, right ? box.x + box.width - textWidth(this.assets, line) * scale : box.x, box.y + index * 10 * scale, color, { shadow: true, scale })
    })
  }
}
