// The page has to open on slow phones and small TVs, so its JavaScript has a limit. Counted is what
// travels over the wire: compressed, with everything the HTML file pulls in.
import { readFileSync } from 'node:fs'
import { gzipSync } from 'node:zlib'

const limits = { 'index.html': 80, 'tv.html': 4 } // in kB

let tooBig = false
for (const [page, limit] of Object.entries(limits)) {
  const html = readFileSync(`dist/${page}`, 'utf8')
  const scripts = [...html.matchAll(/(?:src|href)="\/(assets\/[^"]+\.js)"/g)].map((match) => match[1])
  const bytes = scripts.reduce((sum, file) => sum + gzipSync(readFileSync(`dist/${file}`)).length, 0)
  const size = bytes / 1000
  tooBig ||= size > limit
  console.log(`Size: ${page} loads ${size.toFixed(1)} kB of JavaScript, the limit is ${limit} kB${size > limit ? '. TOO BIG' : ''}`)
}
if (tooBig) process.exit(1)
