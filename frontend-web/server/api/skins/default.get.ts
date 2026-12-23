const SKIN_URL = 'https://textures.minecraft.net/texture/31f477eb1a7beee631c2ca64d06f8f68fa93a3386d04452ab27f43acdf1b60cb'
const MAX_SKIN_BYTES = 64 * 1024

const loadDefaultSkin = defineCachedFunction(
  async (): Promise<string> => {
    const bytes = new Uint8Array(await $fetch<ArrayBuffer>(SKIN_URL, { responseType: 'arrayBuffer', timeout: 5000 }))
    if (bytes.byteLength > MAX_SKIN_BYTES || String.fromCharCode(...bytes.subarray(1, 4)) !== 'PNG') {
      throw new Error('The skin service did not return a PNG')
    }
    return btoa(String.fromCharCode(...bytes))
  },
  { name: 'default-skin', getKey: () => 'steve', maxAge: 86_400 }
)

export default defineEventHandler(async (event) => {
  const encoded = await loadDefaultSkin().catch(() => null)
  if (!encoded) {
    throw createError({ statusCode: 502, statusMessage: 'The skin could not be loaded' })
  }
  setResponseHeaders(event, { 'Content-Type': 'image/png', 'Cache-Control': 'public, max-age=86400' })
  return Uint8Array.from(atob(encoded), (character) => character.charCodeAt(0))
})
