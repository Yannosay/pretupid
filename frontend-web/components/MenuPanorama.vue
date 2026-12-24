<template>
  <canvas ref="canvas" aria-hidden="true" />
</template>

<script setup lang="ts">
import front from '@shared/minecraft/panorama/0.webp'
import right from '@shared/minecraft/panorama/1.webp'
import back from '@shared/minecraft/panorama/2.webp'
import left from '@shared/minecraft/panorama/3.webp'
import top from '@shared/minecraft/panorama/4.webp'
import bottom from '@shared/minecraft/panorama/5.webp'

const SIDES = [front, right, back, left]
const FIELD_OF_VIEW = 85
const PITCH = (-10 * Math.PI) / 180
const DEGREES_PER_SECOND = 2

const canvas = ref<HTMLCanvasElement | null>(null)
let disposed = false
let cleanup: (() => void) | null = null

onMounted(async () => {
  const element = canvas.value
  if (!element) return
  await nearViewport(element)
  if (disposed) return
  const three = await import('three')
  if (disposed) return
  let renderer: InstanceType<typeof three.WebGLRenderer>
  try {
    renderer = new three.WebGLRenderer({ canvas: element, antialias: false, preserveDrawingBuffer: true, powerPreference: 'low-power' })
  } catch {
    return
  }
  const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  const scene = new three.Scene()
  const camera = new three.PerspectiveCamera(FIELD_OF_VIEW, 16 / 9, 0.05, 10)
  camera.rotation.order = 'YXZ'
  camera.rotation.x = PITCH
  const geometry = new three.PlaneGeometry(2, 2)
  const loader = new three.TextureLoader()
  const materials: InstanceType<typeof three.MeshBasicMaterial>[] = []
  let visible = false
  let request = 0

  const render = (now: number) => {
    request = 0
    if (!reduced) camera.rotation.y = (-(now / 1000) * DEGREES_PER_SECOND * Math.PI) / 180
    renderer.render(scene, camera)
    if (visible && !reduced) wake()
  }
  const wake = () => {
    if (!request) request = requestAnimationFrame(render)
  }
  const face = (source: string) => {
    const texture = loader.load(source, wake)
    texture.colorSpace = three.SRGBColorSpace
    texture.wrapS = three.ClampToEdgeWrapping
    texture.wrapT = three.ClampToEdgeWrapping
    texture.generateMipmaps = false
    texture.minFilter = three.LinearFilter
    const material = new three.MeshBasicMaterial({ map: texture })
    materials.push(material)
    const mesh = new three.Mesh(geometry, material)
    scene.add(mesh)
    return mesh
  }
  SIDES.forEach((source, index) => {
    const mesh = face(source)
    const angle = (index * Math.PI) / 2
    mesh.position.set(Math.sin(angle), 0, -Math.cos(angle))
    mesh.rotation.y = -angle
  })
  const ceiling = face(top)
  ceiling.position.y = 1
  ceiling.rotation.x = Math.PI / 2
  const floor = face(bottom)
  floor.position.y = -1
  floor.rotation.x = -Math.PI / 2

  const resizer = new ResizeObserver(() => {
    const { clientWidth, clientHeight } = element
    if (!clientWidth || !clientHeight) return
    renderer.setPixelRatio(Math.min(2, window.devicePixelRatio || 1))
    renderer.setSize(clientWidth, clientHeight, false)
    camera.aspect = clientWidth / clientHeight
    camera.updateProjectionMatrix()
    wake()
  })
  resizer.observe(element)
  const observer = new IntersectionObserver((entries) => {
    visible = entries.some((entry) => entry.isIntersecting)
    if (visible) wake()
  })
  observer.observe(element)

  cleanup = () => {
    resizer.disconnect()
    observer.disconnect()
    if (request) cancelAnimationFrame(request)
    materials.forEach((material) => {
      material.map?.dispose()
      material.dispose()
    })
    geometry.dispose()
    renderer.dispose()
  }
})

onBeforeUnmount(() => {
  disposed = true
  cleanup?.()
})
</script>
