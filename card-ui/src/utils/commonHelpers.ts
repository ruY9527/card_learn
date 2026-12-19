/**
 * 前端通用无副作用工具（消除跨页面重复的树扁平化、难度标签与文件下载样板）
 */

export function flattenTree<T extends { children?: T[] }>(nodes: T[]): T[] {
  const result: T[] = []
  const walk = (list: T[]) => {
    list.forEach((node) => {
      result.push(node)
      if (node.children && node.children.length > 0) {
        walk(node.children)
      }
    })
  }
  walk(nodes || [])
  return result
}

export function getDifficultyTagType(level: number): 'success' | 'warning' | 'danger' {
  if (level <= 2) return 'success'
  if (level === 3) return 'warning'
  return 'danger'
}

export function downloadTextFile(content: string, filename: string, mime = 'text/markdown;charset=utf-8') {
  const blob = new Blob([content], { type: mime })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  URL.revokeObjectURL(url)
}
