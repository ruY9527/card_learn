import { onBeforeUnmount, onMounted } from 'vue'

export interface StudyShortcutHandlers {
  isDisabled?: () => boolean
  onFlipOrReveal: () => void
  onRate: (status: 0 | 1 | 2) => void
  onPrev: () => void
  onNext: () => void
  onToggleFavorite?: () => void
  onToggleAi?: () => void
  onToggleNote?: () => void
  onToggleQuestions?: () => void
  onToggleHelp: () => void
}

function isEditableTarget(target: EventTarget | null): boolean {
  if (!(target instanceof HTMLElement)) {
    return false
  }
  const tag = target.tagName
  if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') {
    return true
  }
  return target.isContentEditable || Boolean(target.closest('[contenteditable="true"]'))
}

/**
 * PC 学习端键盘快捷键绑定（v1.8）
 * Space/Enter 翻转或揭晓 Cloze | 1/2/3 评分 | ←/→ 切卡 | F 收藏 | A 伴学 | ? 帮助
 */
export function useStudyShortcuts(handlers: StudyShortcutHandlers) {
  const handleKeyDown = (event: KeyboardEvent) => {
    if (event.ctrlKey || event.metaKey || event.altKey) {
      return
    }
    if (isEditableTarget(event.target)) {
      return
    }
    if (handlers.isDisabled && handlers.isDisabled()) {
      return
    }

    const key = event.key
    if (key === ' ' || key === 'Enter') {
      event.preventDefault()
      handlers.onFlipOrReveal()
      return
    }
    if (key === '1') {
      event.preventDefault()
      handlers.onRate(0)
      return
    }
    if (key === '2') {
      event.preventDefault()
      handlers.onRate(1)
      return
    }
    if (key === '3') {
      event.preventDefault()
      handlers.onRate(2)
      return
    }
    if (key === 'ArrowLeft' || key === 'k' || key === 'K') {
      event.preventDefault()
      handlers.onPrev()
      return
    }
    if (key === 'ArrowRight' || key === 'j' || key === 'J') {
      event.preventDefault()
      handlers.onNext()
      return
    }
    if ((key === 'f' || key === 'F') && handlers.onToggleFavorite) {
      event.preventDefault()
      handlers.onToggleFavorite()
      return
    }
    if ((key === 'a' || key === 'A') && handlers.onToggleAi) {
      event.preventDefault()
      handlers.onToggleAi()
      return
    }
    if ((key === 'n' || key === 'N') && handlers.onToggleNote) {
      event.preventDefault()
      handlers.onToggleNote()
      return
    }
    if ((key === 'q' || key === 'Q') && handlers.onToggleQuestions) {
      event.preventDefault()
      handlers.onToggleQuestions()
      return
    }
    if (key === '?' || (key === '/' && event.shiftKey)) {
      event.preventDefault()
      handlers.onToggleHelp()
    }
  }

  onMounted(() => {
    window.addEventListener('keydown', handleKeyDown)
  })

  onBeforeUnmount(() => {
    window.removeEventListener('keydown', handleKeyDown)
  })
}
