const HEART = ['01010', '11111', '11111', '01110', '00100']

function noise(index: number, salt: number): number {
  const value = Math.sin(index * 127.1 + salt * 311.7) * 43758.5453
  return value - Math.floor(value)
}

function fraction(value: number): number {
  return value - Math.floor(value)
}

function edges(life: number): number {
  return Math.min(1, life * 6, (1 - life) * 6)
}

export const MENU_EFFECTS = [
  { value: 'NONE', label: 'None' },
  { value: 'FIREFLIES', label: 'Fireflies' },
  { value: 'SNOW', label: 'Snow' },
  { value: 'RAIN', label: 'Rain' },
  { value: 'EMBERS', label: 'Embers' },
  { value: 'HEARTS', label: 'Hearts' },
  { value: 'PETALS', label: 'Petals' },
  { value: 'BUBBLES', label: 'Bubbles' },
  { value: 'STARS', label: 'Stars' },
  { value: 'FOG', label: 'Fog' }
]

export function drawMenuEffect(context: CanvasRenderingContext2D, effect: string, color: string, amount: number, seconds: number, width: number, height: number) {
  if (effect === 'NONE') return
  context.fillStyle = color
  if (effect === 'FOG') {
    for (let band = 0; band < 14; band++) {
      context.globalAlpha = (amount / 255) * 0.6 * (1 - band / 14)
      const drift = Math.sin(seconds * 0.16 + band * 0.55) * width * 0.2
      context.fillRect(width * 0.1 + drift, height - (band + 1) * 10, width * 0.8, 10)
    }
    context.globalAlpha = 1
    return
  }
  for (let i = 0; i < amount; i++) {
    const depth = 0.35 + 0.65 * noise(i, 1)
    const start = noise(i, 2)
    const column = noise(i, 3) * width
    const phase = noise(i, 4) * 6.283
    const size = depth > 0.75 ? 2 : 1
    if (effect === 'SNOW') {
      const life = fraction(start + (seconds * (12 + 22 * depth)) / height)
      context.globalAlpha = 0.35 + 0.6 * depth
      context.fillRect(column + Math.sin(seconds * 0.8 + phase) * 9 * depth, life * (height + 8) - 4, size, size)
    } else if (effect === 'RAIN') {
      const y = fraction(start + (seconds * (320 + 240 * depth)) / height) * (height + 24) - 12
      context.globalAlpha = 0.14 + 0.3 * depth
      context.fillRect(column - y * 0.08, y, 1, 5 + 8 * depth)
    } else if (effect === 'EMBERS') {
      const life = fraction(start + (seconds * (16 + 34 * depth)) / height)
      context.globalAlpha = Math.max(0, (0.55 + 0.45 * Math.sin(seconds * 9 + phase * 3)) * (1 - life) * edges(life))
      context.fillRect(column + Math.sin(seconds * 1.7 + phase) * 12 * depth, height - life * height * 0.9, size, size)
    } else if (effect === 'FIREFLIES') {
      const life = fraction(start + (seconds * (4 + 8 * depth)) / height)
      context.globalAlpha = Math.max(0, (0.55 + 0.45 * Math.sin(seconds * 1.9 + phase)) * (0.25 + 0.4 * depth) * edges(life))
      context.fillRect(column + Math.sin(seconds * 0.47 + phase) * 8, height * (1.05 - life * 1.1), size, size)
    } else if (effect === 'STARS') {
      context.globalAlpha = (0.35 + 0.65 * Math.pow(0.5 + 0.5 * Math.sin(seconds * (0.6 + depth) + phase), 3)) * depth
      context.fillRect(column, start * height * 0.85, size, size)
    } else if (effect === 'PETALS') {
      const life = fraction(start + (seconds * (13 + 16 * depth)) / height)
      const petal = depth > 0.6 ? 3 : 2
      const x = fraction(column / width + seconds * 0.012 * depth) * (width + 20) - 10 + Math.sin(seconds * 1.1 + phase) * 14
      context.globalAlpha = 0.45 + 0.45 * depth
      context.fillRect(x, life * (height + 10) - 5, Math.max(1, petal * Math.abs(Math.sin(seconds * 2.2 + phase))), petal)
    } else if (effect === 'BUBBLES') {
      const life = fraction(start + (seconds * (14 + 26 * depth)) / height)
      const bubble = Math.round(3 + 4 * depth)
      const x = column + Math.sin(seconds * 1.4 + phase) * 7
      const y = height - life * (height + 12)
      context.globalAlpha = 0.5 * edges(life)
      context.fillRect(x + 1, y, bubble - 2, 1)
      context.fillRect(x + 1, y + bubble - 1, bubble - 2, 1)
      context.fillRect(x, y + 1, 1, bubble - 2)
      context.fillRect(x + bubble - 1, y + 1, 1, bubble - 2)
    } else if (effect === 'HEARTS') {
      const life = fraction(start + (seconds * (12 + 18 * depth)) / height)
      const x = column + Math.sin(seconds + phase) * 8
      const y = height - life * (height + 14)
      context.globalAlpha = (0.3 + 0.55 * depth) * edges(life)
      HEART.forEach((row, dy) => [...row].forEach((bit, dx) => bit === '1' && context.fillRect(x + dx * size, y + dy * size, size, size)))
    }
  }
  context.globalAlpha = 1
}
