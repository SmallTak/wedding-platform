import fs from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { createRequire } from 'node:module'

// Export the existing web component artwork for clients that use a static image.
const require = createRequire(import.meta.url)
const { chromium } = require(process.env.BRAND_PLAYWRIGHT_MODULE || 'playwright')
const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..')
const source = `data:image/png;base64,${(await fs.readFile(path.join(root, 'brand/lockup-dark.png'))).toString('base64')}`
const css = (await fs.readFile(path.join(root, 'brand/wordmark-colors.css'), 'utf8'))
  .replaceAll("url('./lockup-dark.png')", `url('${source}')`)
const browser = await chromium.launch({
  headless: true,
  ...(process.env.BRAND_CHROMIUM_PATH ? { executablePath: process.env.BRAND_CHROMIUM_PATH } : {}),
  args: ['--no-sandbox'],
})
try {
  const page = await browser.newPage({ viewport: { width: 1086, height: 362 }, deviceScaleFactor: 1 })
  await page.setContent(`<style>
    html,body{margin:0;background:transparent}
    .brand-wordmark{display:block;width:1086px;height:362px;line-height:0}
    .brand-wordmark>img{display:block;width:100%;height:100%}
    ${css}
  </style><span class="brand-lockup"><span class="brand-wordmark">
    <img src="${source}" alt=""><span class="brand-wordmark-ink"></span>
  </span></span>`)
  await page.locator('img').evaluate(img => img.decode())
  await page.locator('.brand-wordmark-ink').waitFor({ state: 'visible' })
  await page.locator('.brand-wordmark').screenshot({
    path: path.join(root, 'brand/lockup-color.png'),
    omitBackground: true,
  })
  await fs.chmod(path.join(root, 'brand/lockup-color.png'), 0o644)
  console.log('Exported brand/lockup-color.png (1086 × 362, transparent)')
} finally {
  await browser.close()
}
