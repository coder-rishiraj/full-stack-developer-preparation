/**
 * Adds IDE-style vertical indent guides to highlighted code HTML.
 * Each indent level after the first is wrapped in <span class="ig">, which CSS
 * draws as a thin left border. Blank lines inherit the guides of the lines
 * around them so the lines stay unbroken across gaps.
 */
export function addIndentGuides(html: string): string {
  const lines = html.split('\n').map((l) => l.replace(/^\t+/, (t) => '    '.repeat(t.length)))
  const indentOf = (l: string) => (l.trim() === '' ? -1 : l.length - l.trimStart().length)
  const indents = lines.map(indentOf)

  const nonZero = indents.filter((n) => n > 0)
  if (nonZero.length === 0) return html
  const unit = Math.min(...nonZero) >= 4 && nonZero.every((n) => n % 4 === 0) ? 4 : 2

  // Blank lines: use the smaller indent of the nearest non-blank neighbours.
  const effective = indents.map((n, i) => {
    if (n >= 0) return n
    let prev = 0
    for (let j = i - 1; j >= 0; j--) if (indents[j] >= 0) { prev = indents[j]; break }
    let next = 0
    for (let j = i + 1; j < indents.length; j++) if (indents[j] >= 0) { next = indents[j]; break }
    return Math.min(prev, next)
  })

  return lines
    .map((line, i) => {
      const levels = Math.floor(effective[i] / unit)
      if (levels < 2) return line
      const rest = indents[i] < 0 ? '' : line.slice(levels * unit)
      const pad = ' '.repeat(unit)
      return pad + `<span class="ig">${pad}</span>`.repeat(levels - 1) + rest
    })
    .join('\n')
}
