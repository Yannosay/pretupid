import * as THREE from 'three'
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js'

export interface StageWearable {
  kind: WearableKind
  model: PreviewModel
  textureUrl: string | null
}

export type StageView = WearableKind | 'player'

interface EmoteFrame {
  t: number
  x: number
  y: number
  z: number
  px?: number
  py?: number
  pz?: number
}

export interface StageEmote {
  duration: number
  loop: boolean
  hold?: boolean
  ease: string
  parts: Record<string, EmoteFrame[] | undefined>
}

type PartName = 'head' | 'body' | 'right_arm' | 'left_arm' | 'right_leg' | 'left_leg'

interface AnimatedNode {
  object: THREE.Object3D
  position: THREE.Vector3
  rotation: THREE.Euler
  channels: PreviewChannel[]
}

interface Built {
  root: THREE.Group
  animated: AnimatedNode[]
  dispose: () => void
}

const DEGREES = Math.PI / 180
const LOOPED_EMOTE_SECONDS = 6
const SKIN = '#D9A47C'
const HAIR = '#3B2C44'
const HOODIE = '#7F84E8'
const HOODIE_DARK = '#5C61C4'
const TROUSERS = '#3A3558'
const SHOES = '#211F2E'

function box(from: [number, number, number], size: [number, number, number], color: string, accent = color, pattern = 'solid'): PreviewBox {
  return { from, size, color, accent, pattern }
}

const PLAYER: Record<PartName, { pivot: [number, number, number]; boxes: PreviewBox[] }> = {
  head: {
    pivot: [0, 0, 0],
    boxes: [
      box([-4, -8, -4], [8, 8, 8], SKIN),
      box([-4.3, -8.3, -4.3], [8.6, 2.6, 8.6], HAIR),
      box([-4.3, -6, -1], [8.6, 3.6, 5.3], HAIR),
      box([1.6, -6, -4.3], [2.7, 1.4, 1], HAIR),
      box([-3, -4.4, -4.1], [2, 1.4, 0.3], '#FFFFFF', '#FFFFFF', 'glow'),
      box([1, -4.4, -4.1], [2, 1.4, 0.3], '#FFFFFF', '#FFFFFF', 'glow'),
      box([-2, -4.4, -4.2], [1, 1.4, 0.3], HOODIE_DARK, HOODIE_DARK, 'glow'),
      box([1, -4.4, -4.2], [1, 1.4, 0.3], HOODIE_DARK, HOODIE_DARK, 'glow'),
      box([-1, -1.9, -4.1], [2, 0.6, 0.3], '#A8694E')
    ]
  },
  body: {
    pivot: [0, 0, 0],
    boxes: [
      box([-4, 0, -2], [8, 12, 4], HOODIE),
      box([-4.2, 10.4, -2.2], [8.4, 1.6, 4.4], HOODIE_DARK),
      box([-2.6, 6.6, -2.3], [5.2, 3, 0.6], HOODIE_DARK),
      box([-1, 0, -2.3], [2, 1.6, 0.5], SKIN)
    ]
  },
  right_arm: { pivot: [-5, 2, 0], boxes: [box([-3, -2, -2], [4, 9.6, 4], HOODIE, HOODIE_DARK, 'tipped'), box([-3, 7.6, -2], [4, 2.4, 4], SKIN)] },
  left_arm: { pivot: [5, 2, 0], boxes: [box([-1, -2, -2], [4, 9.6, 4], HOODIE, HOODIE_DARK, 'tipped'), box([-1, 7.6, -2], [4, 2.4, 4], SKIN)] },
  right_leg: { pivot: [-1.9, 12, 0], boxes: [box([-2, 0, -2], [4, 9, 4], TROUSERS), box([-2.1, 9, -2.2], [4.1, 3, 4.3], SHOES)] },
  left_leg: { pivot: [1.9, 12, 0], boxes: [box([-2, 0, -2], [4, 9, 4], TROUSERS), box([-2, 9, -2.2], [4.1, 3, 4.3], SHOES)] }
}

function loadImage(url: string): Promise<HTMLImageElement> {
  return new Promise((resolve, reject) => {
    const image = new Image()
    image.crossOrigin = 'anonymous'
    image.onload = () => resolve(image)
    image.onerror = () => reject(new Error('The texture could not be loaded'))
    image.src = url
  })
}

function nodeObject(node: BakedNode, material: THREE.Material, animated: AnimatedNode[]): THREE.Group {
  const group = new THREE.Group()
  group.position.set(...node.pivot)
  group.rotation.set(node.rotation[0] * DEGREES, node.rotation[1] * DEGREES, node.rotation[2] * DEGREES, 'ZYX')
  if (node.quads.length > 0) {
    const positions: number[] = []
    const uvs: number[] = []
    const normals: number[] = []
    const indices: number[] = []
    for (const quad of node.quads) {
      const start = positions.length / 3
      positions.push(...quad.positions)
      uvs.push(...quad.uvs)
      for (let i = 0; i < 4; i++) {
        normals.push(...quad.normal)
      }
      indices.push(start, start + 1, start + 2, start, start + 2, start + 3)
    }
    const geometry = new THREE.BufferGeometry()
    geometry.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3))
    geometry.setAttribute('uv', new THREE.Float32BufferAttribute(uvs, 2))
    geometry.setAttribute('normal', new THREE.Float32BufferAttribute(normals, 3))
    geometry.setIndex(indices)
    group.add(new THREE.Mesh(geometry, material))
  }
  if (node.animations.length > 0) {
    animated.push({ object: group, position: group.position.clone(), rotation: group.rotation.clone(), channels: node.animations })
  }
  for (const child of node.children) {
    group.add(nodeObject(child, material, animated))
  }
  return group
}

function buildModel(model: PreviewModel, image: HTMLImageElement | null): Built {
  const baked = bakeWearable(model, image)
  const texture = new THREE.CanvasTexture(baked.canvas)
  texture.magFilter = THREE.NearestFilter
  texture.minFilter = THREE.NearestFilter
  texture.colorSpace = THREE.SRGBColorSpace
  const material = new THREE.MeshLambertMaterial({ map: texture, alphaTest: 0.1, side: THREE.DoubleSide })
  const root = new THREE.Group()
  const animated: AnimatedNode[] = []
  for (const node of baked.nodes) {
    root.add(nodeObject(node, material, animated))
  }
  return {
    root,
    animated,
    dispose: () => {
      root.parent?.remove(root)
      root.traverse((object) => {
        if (object instanceof THREE.Mesh) {
          object.geometry.dispose()
        }
      })
      material.dispose()
      texture.dispose()
    }
  }
}

function applyChannels(animated: AnimatedNode[], time: number, motion: number, crouching: boolean) {
  for (const { object, position, rotation, channels } of animated) {
    object.position.copy(position)
    object.rotation.copy(rotation)
    object.scale.set(1, 1, 1)
    for (const channel of channels) {
      const value = channelValue(channel, time, motion, crouching)
      if (channel.property === 'scale') {
        object.scale.multiplyScalar(value)
        continue
      }
      const axis = channel.property.slice(-1).toLowerCase() as 'x' | 'y' | 'z'
      if (channel.property.startsWith('rot')) {
        object.rotation[axis] += value * DEGREES
      } else if (channel.property.startsWith('scale')) {
        object.scale[axis] *= value
      } else {
        object.position[axis] += value
      }
    }
  }
}

function sampleEmote(frames: EmoteFrame[], progress: number, smooth: boolean): number[] {
  const values = (frame: EmoteFrame) => [frame.x, frame.y, frame.z, frame.px ?? 0, frame.py ?? 0, frame.pz ?? 0]
  const next = frames.findIndex((frame) => progress <= frame.t)
  if (next === 0) {
    return values(frames[0]!)
  }
  if (next < 0) {
    return values(frames[frames.length - 1]!)
  }
  const from = frames[next - 1]!
  const to = frames[next]!
  let t = (progress - from.t) / Math.max(1e-4, to.t - from.t)
  if (smooth) {
    t = t * t * (3 - 2 * t)
  }
  const end = values(to)
  return values(from).map((value, index) => value + (end[index]! - value) * t)
}

function lights(scene: THREE.Scene) {
  scene.add(new THREE.AmbientLight(0xffffff, 1.9))
  const sun = new THREE.DirectionalLight(0xffffff, 1.7)
  sun.position.set(30, 60, 40)
  scene.add(sun)
}

function modelSpace(parent: THREE.Object3D): THREE.Group {
  const turn = new THREE.Group()
  turn.rotation.y = Math.PI
  parent.add(turn)
  const flip = new THREE.Group()
  flip.scale.set(-1, -1, 1)
  turn.add(flip)
  return flip
}

export class WearableStage {
  walking = false
  crouching = false

  private readonly renderer: THREE.WebGLRenderer
  private readonly scene = new THREE.Scene()
  private readonly camera = new THREE.PerspectiveCamera(35, 1, 1, 500)
  private readonly controls: OrbitControls
  private readonly resizeObserver: ResizeObserver
  private readonly visibility: IntersectionObserver
  private readonly emoteRoot = new THREE.Group()
  private readonly parts = {} as Record<PartName, THREE.Group>
  private readonly pet: THREE.Group
  private readonly player: Built[] = []
  private worn: Built[] = []
  private emote: { animation: StageEmote; startedAt: number } | null = null
  private generation = 0
  private frame = 0
  private disposed = false
  private readonly started = performance.now()

  constructor(private readonly canvas: HTMLCanvasElement, zoom: boolean, private readonly still = false) {
    this.renderer = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: true })
    this.renderer.setPixelRatio(Math.min(2, window.devicePixelRatio))
    lights(this.scene)
    this.controls = new OrbitControls(this.camera, canvas)
    this.controls.enablePan = false
    this.controls.enableZoom = zoom
    this.controls.minDistance = 20
    this.controls.maxDistance = 140
    if (!zoom) {
      canvas.style.touchAction = 'pan-y'
    }

    const ground = new THREE.Mesh(new THREE.BoxGeometry(26, 3, 26), new THREE.MeshLambertMaterial({ color: 0x4a4366 }))
    ground.position.y = -1.51
    this.scene.add(ground, this.emoteRoot)
    const body = modelSpace(this.emoteRoot)
    const offset = new THREE.Group()
    offset.position.y = -24
    body.add(offset)
    for (const [name, part] of Object.entries(PLAYER) as [PartName, (typeof PLAYER)[PartName]][]) {
      const group = new THREE.Group()
      group.position.set(...part.pivot)
      group.rotation.order = 'ZYX'
      const built = buildModel({ nodes: [{ name, boxes: part.boxes }] }, null)
      group.add(built.root)
      offset.add(group)
      this.parts[name] = group
      this.player.push(built)
    }
    const petAnchor = new THREE.Group()
    petAnchor.position.set(-13.6, 24.8, -2)
    this.scene.add(petAnchor)
    this.pet = modelSpace(petAnchor)

    if (still) {
      this.controls.addEventListener('change', () => this.paint())
    }
    this.show('player')
    this.resizeObserver = new ResizeObserver(() => this.resize())
    this.resizeObserver.observe(canvas)
    this.visibility = new IntersectionObserver(([entry]) => this.run(entry?.isIntersecting ?? true))
    this.visibility.observe(canvas)
    this.resize()
  }

  async wear(items: StageWearable[]): Promise<void> {
    const generation = ++this.generation
    const images = await Promise.all(items.map((item) => (item.textureUrl && item.model.textureWidth ? loadImage(item.textureUrl) : null)))
    if (this.disposed || generation !== this.generation) {
      return
    }
    this.worn.forEach((built) => built.dispose())
    this.worn = []
    items.forEach((item, index) => {
      const built = buildModel(item.model, images[index]!)
      this.worn.push(built)
      const anchor = item.kind === 'hat' ? this.parts.head : item.kind === 'back' ? this.parts.body : this.pet
      anchor.add(built.root)
    })
    this.paintOnce()
  }

  show(view: StageView) {
    const behind = view === 'back'
    const distance = view === 'player' ? 1.12 : 1
    this.camera.position.set((behind ? -36 : 36) * distance, 34, (behind ? -70 : 70) * distance)
    this.controls.target.set(view === 'pet' ? -6 : view === 'player' ? -3 : 0, view === 'hat' ? 24 : 19, 0)
    this.controls.update()
    this.paintOnce()
  }

  play(animation: StageEmote) {
    this.emote = { animation, startedAt: performance.now() }
    if (this.still) {
      this.emote.startedAt -= animation.duration * 500
      this.paintOnce()
    }
  }

  dispose() {
    this.disposed = true
    this.run(false)
    this.resizeObserver.disconnect()
    this.visibility.disconnect()
    this.controls.dispose()
    this.worn.concat(this.player).forEach((built) => built.dispose())
    this.scene.traverse((object) => {
      if (object instanceof THREE.Mesh) {
        object.geometry.dispose()
        ;(object.material as THREE.Material).dispose()
      }
    })
    this.renderer.dispose()
  }

  private run(active: boolean) {
    cancelAnimationFrame(this.frame)
    this.frame = 0
    if (!active || this.disposed) {
      return
    }
    if (this.still) {
      this.paint()
      return
    }
    const step = () => {
      this.frame = requestAnimationFrame(step)
      this.controls.update()
      this.paint()
    }
    step()
  }

  private paintOnce() {
    if (this.still) {
      this.paint()
    }
  }

  private paint() {
    const now = performance.now()
    const time = this.still ? 0 : ((now - this.started) / 1000) * 20
    const motion = this.walking ? 1 : 0
    this.pose(time, motion)
    this.poseEmote(now)
    for (const built of this.worn) {
      applyChannels(built.animated, time, motion, this.crouching)
    }
    this.renderer.render(this.scene, this.camera)
  }

  private pose(time: number, motion: number) {
    const { parts, crouching } = this
    const swing = Math.cos(time * 0.6662) * 1.4 * motion
    const lean = crouching ? 0.4 : 0
    parts.head.rotation.set(0, 0, 0)
    parts.body.rotation.set(crouching ? 0.5 : 0, 0, 0)
    parts.right_arm.rotation.set(-swing * 0.5 + lean, 0, 0.05)
    parts.left_arm.rotation.set(swing * 0.5 + lean, 0, -0.05)
    parts.right_leg.rotation.set(swing, 0, 0)
    parts.left_leg.rotation.set(-swing, 0, 0)
    parts.body.position.y = crouching ? 3.2 : 0
    parts.head.position.y = crouching ? 4.2 : 0
    parts.right_arm.position.y = crouching ? 5.2 : 2
    parts.left_arm.position.y = crouching ? 5.2 : 2
    parts.right_leg.position.set(-1.9, crouching ? 12.2 : 12, crouching ? 4 : 0)
    parts.left_leg.position.set(1.9, crouching ? 12.2 : 12, crouching ? 4 : 0)
    this.emoteRoot.position.set(0, 0, 0)
    this.emoteRoot.rotation.set(0, 0, 0)
  }

  private poseEmote(now: number) {
    if (!this.emote) {
      return
    }
    const { animation, startedAt } = this.emote
    const seconds = (now - startedAt) / 1000
    const endless = animation.loop || animation.hold === true
    const length = endless ? LOOPED_EMOTE_SECONDS : animation.duration
    if (seconds > length && !this.still) {
      this.emote = null
      return
    }
    const progress = animation.loop ? (seconds / animation.duration) % 1 : Math.min(1, seconds / animation.duration)
    const weight = this.still ? 1 : Math.min(1, seconds / 0.15, (length - seconds) / 0.15)
    for (const [name, frames] of Object.entries(animation.parts)) {
      if (!frames?.length) {
        continue
      }
      const [x, y, z, px, py, pz] = sampleEmote(frames, progress, animation.ease !== 'linear') as [number, number, number, number, number, number]
      if (name === 'root') {
        this.emoteRoot.position.set(-px * weight, py * weight, -pz * weight)
        this.emoteRoot.rotation.set(-x * DEGREES * weight, y * DEGREES * weight, -z * DEGREES * weight, 'YXZ')
        continue
      }
      const part = this.parts[name as PartName]
      if (part) {
        part.rotation.x += (x * DEGREES - part.rotation.x) * weight
        part.rotation.y += (y * DEGREES - part.rotation.y) * weight
        part.rotation.z += (z * DEGREES - part.rotation.z) * weight
      }
    }
  }

  private resize() {
    const { clientWidth, clientHeight } = this.canvas
    if (clientWidth === 0 || clientHeight === 0) {
      return
    }
    this.renderer.setSize(clientWidth, clientHeight, false)
    this.camera.aspect = clientWidth / clientHeight
    this.camera.updateProjectionMatrix()
    this.paint()
  }
}

export async function renderWearableIcons(items: StageWearable[], size: number): Promise<string[]> {
  const canvas = document.createElement('canvas')
  const renderer = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: true, preserveDrawingBuffer: true })
  renderer.setSize(size, size, false)
  const icons: string[] = []
  try {
    for (const item of items) {
      const scene = new THREE.Scene()
      lights(scene)
      let built: Built | null = null
      try {
        const image = item.textureUrl && item.model.textureWidth ? await loadImage(item.textureUrl) : null
        built = buildModel(item.model, image)
        applyChannels(built.animated, 0, 0, false)
        modelSpace(scene).add(built.root)
        scene.updateMatrixWorld(true)
        const bounds = new THREE.Box3().setFromObject(built.root)
        const center = bounds.getCenter(new THREE.Vector3())
        const radius = bounds.getSize(new THREE.Vector3()).length() * 0.42
        const camera = new THREE.OrthographicCamera(-radius, radius, radius, -radius, 0.1, 400)
        const side = item.kind === 'back' ? -1 : 1
        camera.position.set(center.x + 60 * side, center.y + 45, center.z + 100 * side)
        camera.lookAt(center)
        renderer.render(scene, camera)
        icons.push(canvas.toDataURL('image/png'))
      } catch {
        icons.push('')
      } finally {
        built?.dispose()
      }
    }
  } finally {
    renderer.dispose()
    renderer.forceContextLoss()
  }
  return icons
}
