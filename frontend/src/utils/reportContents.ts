import { fromMarkdown } from 'mdast-util-from-markdown'
import { toString } from 'mdast-util-to-string'

export function reportSectionId(line: number) {
  return `report-section-${line}`
}

export function reportContents(body: string) {
  return fromMarkdown(body).children.flatMap((node) => {
    if (node.type !== 'heading' || (node.depth !== 2 && node.depth !== 3) || !node.position) return []

    const title = toString(node, { includeHtml: false }).trim()
    if (!title) return []

    return [{ id: reportSectionId(node.position.start.line), title, depth: node.depth }]
  })
}
