export type BlockId = 'grass' | 'dirt' | 'stone' | 'sand' | 'amethyst' | 'gold' | 'emerald' | 'tnt'

export interface Particle {
  x: number
  y: number
  vx: number
  vy: number
  life: number
  color: string
}

interface Falling {
  id: BlockId
  x: number
  y: number
  speed: number
}

interface Fuse {
  x: number
  y: number
  left: number
}

export const HOTBAR: BlockId[] = ['tnt', 'grass', 'dirt', 'stone', 'sand', 'amethyst', 'gold', 'emerald']
export const BLOCK_NAMES: Record<BlockId, string> = {
  grass: 'Grass Block',
  dirt: 'Dirt',
  stone: 'Stone',
  sand: 'Sand',
  amethyst: 'Block of Amethyst',
  gold: 'Gold Ore',
  emerald: 'Emerald Ore',
  tnt: 'TNT'
}

const HARDNESS: Record<BlockId, number> = { grass: 0.18, dirt: 0.16, stone: 0.32, sand: 0.14, amethyst: 0.38, gold: 0.42, emerald: 0.42, tnt: 0 }
const FUSE_SECONDS = 1.1
const CHAIN_SECONDS = 0.18
const BLAST_RADIUS = 2.7
const GRAVITY = 26
const START_TNT = 5
const DIGIT_WIDTH = 5
const DIGIT_HEIGHT = 7
const GLYPHS: Record<string, string[]> = {
  '0': ['01110', '11011', '11011', '11011', '11011', '11011', '01110'],
  '1': ['00110', '01110', '00110', '00110', '00110', '00110', '01111'],
  '2': ['11110', '00011', '00011', '01110', '11000', '11000', '11111'],
  '3': ['11110', '00011', '00011', '01110', '00011', '00011', '11110'],
  '4': ['11011', '11011', '11011', '11111', '00011', '00011', '00011'],
  '5': ['11111', '11000', '11110', '00011', '00011', '11011', '01110'],
  '6': ['01110', '11000', '11110', '11011', '11011', '11011', '01110'],
  '7': ['11111', '00011', '00110', '00110', '01100', '01100', '01100'],
  '8': ['01110', '11011', '11011', '01110', '11011', '11011', '01110'],
  '9': ['01110', '11011', '11011', '01111', '00011', '00011', '01110']
}

function random(seed: number): () => number {
  let state = seed >>> 0 || 1
  return () => {
    state ^= state << 13
    state ^= state >>> 17
    state ^= state << 5
    return (state >>> 0) / 4294967296
  }
}

export class BlockWorld {
  readonly columns: number
  readonly rows: number
  readonly surface: number[] = []
  readonly inventory: Record<BlockId, number> = { grass: 0, dirt: 0, stone: 0, sand: 0, amethyst: 0, gold: 0, emerald: 0, tnt: START_TNT }
  particles: Particle[] = []
  falling: Falling[] = []
  fuses: Fuse[] = []
  mining: { x: number; y: number; progress: number } | null = null
  shake = 0
  cleared = false
  private cells: (BlockId | null)[]
  private readonly palettes: Record<BlockId, string[]>
  private readonly effects: boolean

  constructor(columns: number, rows: number, label: string, palettes: Record<BlockId, string[]>, effects: boolean, seed = Math.floor(Math.random() * 1e9)) {
    this.columns = columns
    this.rows = rows
    this.palettes = palettes
    this.effects = effects
    this.cells = new Array(columns * rows).fill(null)
    this.generate(label, random(seed))
  }

  get(x: number, y: number): BlockId | null {
    return this.inside(x, y) ? this.cells[y * this.columns + x] : null
  }

  inside(x: number, y: number): boolean {
    return x >= 0 && y >= 0 && x < this.columns && y < this.rows
  }

  get active(): boolean {
    return this.particles.length > 0 || this.falling.length > 0 || this.fuses.length > 0 || this.mining !== null || this.shake > 0
  }

  fuse(x: number, y: number): Fuse | undefined {
    return this.fuses.find((entry) => entry.x === x && entry.y === y)
  }

  mine(x: number, y: number) {
    const id = this.get(x, y)
    if (!id) {
      this.mining = null
    } else if (id === 'tnt') {
      this.mining = null
      this.ignite(x, y, FUSE_SECONDS)
    } else if (!this.mining || this.mining.x !== x || this.mining.y !== y) {
      this.mining = { x, y, progress: 0 }
    }
  }

  finishMining() {
    if (this.mining) this.mining.progress = 1
  }

  place(x: number, y: number, id: BlockId): boolean {
    if (!this.inside(x, y) || this.get(x, y) || this.inventory[id] <= 0) return false
    this.inventory[id]--
    this.set(x, y, id)
    this.settle(x, y)
    return true
  }

  step(seconds: number) {
    if (this.mining) this.stepMining(seconds)
    for (const fuse of [...this.fuses]) {
      fuse.left -= seconds
      if (fuse.left <= 0) this.explode(fuse)
    }
    for (const block of [...this.falling]) this.stepFalling(block, seconds)
    for (const particle of this.particles) {
      particle.vy += GRAVITY * seconds
      particle.x += particle.vx * seconds
      particle.y += particle.vy * seconds
      particle.life -= seconds
    }
    this.particles = this.particles.filter((particle) => particle.life > 0)
    this.shake = Math.max(0, this.shake - seconds * 2.4)
  }

  private set(x: number, y: number, id: BlockId | null) {
    this.cells[y * this.columns + x] = id
  }

  private generate(label: string, next: () => number) {
    const text = [...label].filter((glyph) => GLYPHS[glyph])
    const textWidth = text.length * (DIGIT_WIDTH + 1) - 1
    const left = Math.floor((this.columns - textWidth) / 2)
    const top = Math.max(4, Math.floor((this.rows - DIGIT_HEIGHT) / 2) + 1)
    const phase = next() * 6
    for (let x = 0; x < this.columns; x++) {
      const level = Math.round(top - 2 + Math.sin(x * 0.32 + phase) * 0.9)
      this.surface.push(level)
      const beach = Math.sin(x * 0.21 + phase * 2) > 0.82
      for (let y = level; y < this.rows; y++) {
        const depth = y - level
        const ore = next()
        const deep = ore < 0.035 ? 'gold' : ore < 0.06 ? 'emerald' : 'stone'
        this.set(x, y, beach && depth < 2 ? 'sand' : depth === 0 ? 'grass' : depth === 1 ? 'dirt' : deep)
      }
    }
    text.forEach((glyph, index) => {
      GLYPHS[glyph].forEach((line, y) => {
        ;[...line].forEach((bit, x) => {
          const cellX = left + index * (DIGIT_WIDTH + 1) + x
          if (bit === '1' && this.inside(cellX, top + y)) this.set(cellX, top + y, 'amethyst')
        })
      })
    })
  }

  private stepMining(seconds: number) {
    const target = this.mining
    if (!target) return
    const id = this.get(target.x, target.y)
    if (!id) {
      this.mining = null
      return
    }
    target.progress += seconds / HARDNESS[id]
    if (target.progress < 1) return
    this.mining = null
    this.inventory[id]++
    this.remove(target.x, target.y, 10, 4)
  }

  private remove(x: number, y: number, amount: number, force: number) {
    const id = this.get(x, y)
    if (!id) return
    this.set(x, y, null)
    this.burst(x, y, id, amount, force)
    if (id === 'amethyst' && !this.cleared && !this.cells.includes('amethyst') && !this.falling.some((block) => block.id === 'amethyst')) this.cleared = true
    this.settle(x, y - 1)
  }

  private burst(x: number, y: number, id: BlockId, amount: number, force: number) {
    if (!this.effects) return
    for (let i = 0; i < amount; i++) {
      this.particles.push({
        x: x + Math.random(),
        y: y + Math.random(),
        vx: (Math.random() - 0.5) * force * 2,
        vy: -Math.random() * force * 1.6,
        life: 0.35 + Math.random() * 0.5,
        color: this.palettes[id][Math.floor(Math.random() * this.palettes[id].length)]
      })
    }
  }

  private settle(x: number, y: number) {
    let row = y
    while (this.get(x, row) === 'sand' && row + 1 < this.rows && !this.get(x, row + 1)) {
      this.set(x, row, null)
      this.falling.push({ id: 'sand', x, y: row, speed: 0 })
      row--
    }
  }

  private stepFalling(block: Falling, seconds: number) {
    block.speed += GRAVITY * seconds
    block.y += Math.min(0.9, block.speed * seconds)
    const row = Math.floor(block.y)
    if (row + 1 < this.rows && !this.get(block.x, row + 1)) return
    let landing = Math.min(this.rows - 1, row)
    while (landing > 0 && this.get(block.x, landing)) landing--
    this.falling.splice(this.falling.indexOf(block), 1)
    this.set(block.x, landing, block.id)
  }

  private ignite(x: number, y: number, seconds: number) {
    const existing = this.fuse(x, y)
    if (existing) existing.left = Math.min(existing.left, seconds)
    else this.fuses.push({ x, y, left: seconds })
  }

  private explode(fuse: Fuse) {
    this.fuses.splice(this.fuses.indexOf(fuse), 1)
    if (this.get(fuse.x, fuse.y) !== 'tnt') return
    this.remove(fuse.x, fuse.y, 16, 9)
    if (this.effects) this.shake = 1
    const reach = Math.ceil(BLAST_RADIUS)
    for (let y = fuse.y - reach; y <= fuse.y + reach; y++) {
      for (let x = fuse.x - reach; x <= fuse.x + reach; x++) {
        if (Math.hypot(x - fuse.x, y - fuse.y) > BLAST_RADIUS) continue
        const id = this.get(x, y)
        if (id === 'tnt') this.ignite(x, y, CHAIN_SECONDS)
        else if (id) {
          this.inventory[id]++
          this.remove(x, y, 5, 8)
        }
      }
    }
  }
}
